#!/usr/bin/env python3
"""Generate / validate data/setdata.json — the remote set data the app pulls on
launch (see RemoteData.java) so a new TFT set works without a new APK.

Two modes:

  gen_setdata.py --validate          (default)
      Check data/setdata.json against the same rules RemoteData enforces:
      6 champ rows (index 0 + 5 cost tiers), each tier non-empty, a 6-long
      size row, and a setName. Run this before committing — a payload that
      fails here would be rejected by the app and silently keep stale data.

  gen_setdata.py --from-cdragon [--lang en_us|ko_kr]
      Rebuild the champ table from CommunityDragon's TFT data (same source and
      set-picking heuristic as the old icon fetcher), preserving the existing
      setName / patch / size / gods unless you edit them. CDragon does NOT
      publish pool-bag sizes or the set's god list, so those are carried over
      from the current file — eyeball them against the patch notes.

      --lang ko_kr also fetches CommunityDragon's ko_kr.json and adds a
      "koChamps" table: Korean names aligned index-for-index with "champs",
      matched through CDragon's stable apiName (DA_18_RekSai -> "렉사이").
      "champs" stays the canonical English table, and older app builds simply
      ignore the extra field (RemoteData.validate tolerates unknown keys).

Run --from-cdragon only where CDragon is reachable, then --validate the result.
"""

import json
import re
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "data/setdata.json"
SETDATA = ROOT / "app/src/main/java/com/xanfiend/tftoverlay/SetData.java"
CDRAGON = "https://raw.communitydragon.org/latest"
# Hangul syllables (U+AC00-U+D7A3) must survive normalization: the Korean client
# shows "아칼리" where the English client shows "Akali".
HANGUL = "\uac00-\ud7a3"


def norm(name) -> str:
    """Matching key: lowercase ASCII alphanumerics + Hangul syllables."""
    return re.sub(rf"[^a-z0-9{HANGUL}]", "", (name or "").lower())


def clean_name(name) -> str:
    """Champ-table display name: strip spaces/punctuation, keep case and Hangul."""
    return re.sub(rf"[^A-Za-z0-9{HANGUL}]", "", name or "")


def normalize_lang(lang) -> str:
    """Map a --lang tag to a CommunityDragon file stem (en_us | ko_kr)."""
    l = (lang or "en_us").strip().lower().replace("-", "_")
    if l in ("en", "en_us"):
        return "en_us"
    if l in ("ko", "ko_kr"):
        return "ko_kr"
    raise ValueError(f"unsupported language '{lang}' (use en_us or ko_kr)")


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "tft-scryer-setdata-gen"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def setdata_champs() -> list[str]:
    """Flat champion list from the bundled SetData.java — used to pick the right
    CDragon set even when set numbering and in-game branding have drifted."""
    src = SETDATA.read_text()
    m = re.search(r"CHAMPS\s*=\s*\{(.*?)\n\s*\};", src, re.S)
    if not m:
        sys.exit("could not find CHAMPS block in SetData.java")
    return re.findall(rf'"([A-Za-z0-9{HANGUL}]+)"', m.group(1))


def _valid_cost(c) -> bool:
    cost = c.get("cost") if isinstance(c, dict) else None
    return isinstance(cost, int) and not isinstance(cost, bool) and 1 <= cost <= 5


def _is_playable(c) -> bool:
    """Shop-playable champion: valid cost 1-5, a non-empty name and >= 1 trait.

    Live CDragon Set 18 also lists two cost-1 entries with no traits that are
    NOT shop champions: DA_18_CrimsonRaptor_Mini ("Tiny Beak": hp/damage null,
    empty ability) and DA_18_AzirSoldier (Azir's summon). The bundled 65-champ
    Set 18 roster excludes Tiny Beak, so traitless entries are dropped here;
    every real Set 18 / Set 19 shop champion carries at least one trait."""
    return (_valid_cost(c) and bool(clean_name(c.get("name", "")))
            and not (isinstance(c.get("traits"), list) and len(c.get("traits")) == 0))


def preserve_spelling(tiers, prev_champs):
    """Keep the previous table's display spelling for champions whose
    normalized name already exists (e.g. CDragon now says "LeBlanc"/"KhaZix"/
    "KogMaw" while data/setdata.json and the bundled SetData.java /
    ChampItemData / ThreatData keys use "Leblanc"/"Khazix"/"Kogmaw").
    Matching is by norm(), so membership and order never change."""
    keep: dict[str, str] = {}
    for row in prev_champs or []:
        if isinstance(row, list):
            for n in row:
                if isinstance(n, str) and n:
                    keep.setdefault(norm(n), n)
    return [[keep.get(norm(n), n) for n in row] for row in tiers]


def select_champs(champions) -> list[list[dict]]:
    """Pick the playable champion entries of a CDragon set into the 6-row table
    (index 0 unused): cost 1-5, non-empty name, >= 1 trait (drops PvE/summon
    mini units), ONE entry per champion name. CDragon lists form/role variants
    as separate entries with the same name (DA_18_Akali_AD / DA_18_Akali_AP,
    DA_Lux18_Base / DA_Lux18_Coven ...); a roster with the same champion twice
    would double-count its pool copies. Duplicates collapse to the
    lexicographically first apiName, and each cost row is sorted by clean
    English name so en/ko rows line up by index."""
    chosen: dict[str, dict] = {}
    for c in champions or []:
        if not isinstance(c, dict):
            continue
        name = clean_name(c.get("name", ""))
        if not name or not _is_playable(c):
            continue
        key = norm(name)
        prev = chosen.get(key)
        if prev is None or (c.get("apiName") or "") < (prev.get("apiName") or ""):
            chosen[key] = c
    tiers: list[list[dict]] = [[] for _ in range(6)]
    for c in chosen.values():
        tiers[c["cost"]].append(c)
    for t in tiers:
        t.sort(key=lambda c: clean_name(c.get("name", "")))
    return tiers


def build_tiers(champions) -> list[list[str]]:
    """Group CDragon champion dicts into the 6-row table (index 0 unused).
    Uses clean_name so Hangul names (ko_kr) are kept instead of being stripped;
    every cost row is sorted."""
    return [[clean_name(c.get("name", "")) for c in row] for row in select_champs(champions)]


def ko_tiers_from(en_champs, ko_champs) -> list[list[str]]:
    """Korean name rows parallel to build_tiers(en_champs): both come from the
    same select_champs() rows and are matched through apiName (the locale-stable
    key), so index i in a Korean row is the same champion as index i in the
    English row. A champion missing from the Korean file falls back to its
    English name so the two tables always keep the same shape."""
    ko_by_api = {}
    for c in ko_champs or []:
        if not isinstance(c, dict):
            continue
        api = c.get("apiName")
        ko = clean_name(c.get("name", ""))
        if api and ko:
            ko_by_api[api] = ko
    out: list[list[str]] = [[] for _ in range(6)]
    for cost, row in enumerate(select_champs(en_champs)):
        out[cost] = [ko_by_api.get(c.get("apiName"), clean_name(c.get("name", ""))) for c in row]
    return out


def pick_localized_set(sets, key, en_champs):
    """Pick the ko_kr counterpart of the English set: the same set key when the
    localized file has it (and it carries champions), otherwise the set sharing
    the most apiNames with the English champions. None when nothing overlaps."""
    if isinstance(sets, dict) and key in sets:
        s = sets[key]
        if isinstance(s, dict) and s.get("champions"):
            return s
    want = {c.get("apiName") for c in (en_champs or []) if isinstance(c, dict) and c.get("apiName")}
    best, best_n = None, 0
    for s in (sets or {}).values():
        if not isinstance(s, dict):
            continue
        got = {c.get("apiName") for c in s.get("champions", []) if isinstance(c, dict) and c.get("apiName")}
        n = len(got & want)
        if n > best_n:
            best, best_n = s, n
    return best


def _is_pos_int(n) -> bool:
    return isinstance(n, int) and not isinstance(n, bool) and n > 0


def _tier_errs(champs, label: str) -> list[str]:
    """Same shape rule as RemoteData.validate / validRosterShape: 6-8 rows, tiers 1-5 non-empty."""
    if not isinstance(champs, list) or not 6 <= len(champs) <= 8:
        return [f"{label}champs must be 6-8 rows (index 0 + 5 cost tiers, up to 2 extra)"]
    return [f"{label}cost-{c} tier is empty" for c in range(1, 6)
            if not isinstance(champs[c], list) or not champs[c]]


def validate(doc: dict) -> list[str]:
    """Mirror RemoteData.validate() and its event-block rules. Returns a list of problems ([] = ok)."""
    errs = []
    if not doc.get("setName"):
        errs.append("missing setName")   # the app only needs the key; an empty name would show blank
    champs = doc.get("champs")
    errs += _tier_errs(champs, "")
    size = doc.get("size")
    if not isinstance(size, list) or not isinstance(champs, list) or len(size) != len(champs):
        errs.append("size must be an array as long as champs (index 0 + one entry per cost tier)")
    elif not all(_is_pos_int(n) for n in size[1:6]):
        errs.append("size[1..5] must be positive integers (the app rejects the file otherwise)")

    # Optional Korean lookup table: same shape as champs, one Korean (or fallback
    # English) name per English entry so index i maps to the same champion.
    kc = doc.get("koChamps")
    if kc is not None:
        if not isinstance(kc, list) or not isinstance(champs, list) or len(kc) != len(champs):
            errs.append("koChamps must be an array as long as champs (index 0 + one row per cost tier)")
        else:
            for i, row in enumerate(kc):
                base = champs[i] if isinstance(champs[i], list) else None
                if not isinstance(row, list):
                    errs.append(f"koChamps[{i}] must be an array")
                elif base is not None and len(row) != len(base):
                    errs.append(f"koChamps[{i}] must have the same length as champs[{i}]")
                elif any(not isinstance(n, str) or not n.strip() for n in row):
                    errs.append(f"koChamps[{i}] entries must be non-empty strings")

    # The app silently DROPS a bad event block and keeps the main set; report it here instead.
    ev = doc.get("event")
    if ev is not None:
        if not isinstance(ev, dict):
            errs.append("event must be an object")
        else:
            errs += _tier_errs(ev.get("champs"), "event ")
            esize = ev.get("size")
            ec = ev.get("champs")
            if esize is not None:
                if not isinstance(esize, list) or not 6 <= len(esize) <= 8:
                    errs.append("event size must be 6-8 entries")
                elif not all(_is_pos_int(n) for n in esize[1:6]):
                    errs.append("event size[1..5] must be positive integers")
            used = esize if isinstance(esize, list) and 6 <= len(esize) <= 8 else size
            if isinstance(ec, list) and isinstance(used, list) and len(used) < len(ec):
                errs.append("event size row is shorter than its champ tiers")
    return errs


def do_validate() -> None:
    if not OUT.exists():
        sys.exit(f"{OUT} does not exist")
    doc = json.loads(OUT.read_text())
    errs = validate(doc)
    if errs:
        print("INVALID:")
        for e in errs:
            print("  - " + e)
        sys.exit(1)
    total = sum(len(t) for t in doc["champs"])
    print(f"OK: {doc['setName']} — {total} champions, sizes {doc['size'][1:]}")


def do_generate(lang: str = "en_us") -> None:
    lang = normalize_lang(lang)
    prev = json.loads(OUT.read_text()) if OUT.exists() else {}
    want = {norm(c) for c in setdata_champs()}

    data = json.loads(fetch(f"{CDRAGON}/cdragon/tft/en_us.json"))
    sets = data.get("sets", {})
    if not sets:
        sys.exit("no sets in cdragon tft data")

    best_key, best_set, best_score = None, None, -1
    for key, s in sets.items():
        names = {norm(c.get("name", "")) for c in s.get("champions", [])}
        score = len(names & want)
        if score > best_score:
            best_key, best_set, best_score = key, s, score
    print(f"using cdragon set {best_key} ({best_set.get('name')}): {best_score} name matches")
    if best_score < len(want) // 2:
        sys.exit(f"weak match ({best_score}/{len(want)}) — current set likely not on CDN yet")

    en_champs = best_set.get("champions", [])
    tiers = preserve_spelling(build_tiers(en_champs), prev.get("champs"))
    doc = {
        "version": 1,
        "setName": prev.get("setName") or best_set.get("name") or best_key,
        "patch": prev.get("patch", ""),
        # CDragon has neither bag sizes nor the god list — carry the current ones
        "size": prev.get("size", [0, 30, 25, 18, 10, 9]),
        "gods": prev.get("gods", []),
        "champs": tiers,
    }

    if lang == "ko_kr":
        ko = json.loads(fetch(f"{CDRAGON}/cdragon/tft/ko_kr.json"))
        ko_set = pick_localized_set(ko.get("sets", {}), best_key, en_champs)
        if ko_set is None:
            sys.exit("ko_kr data has no matching set for the picked cdragon set")
        doc["koChamps"] = ko_tiers_from(en_champs, ko_set.get("champions", []))
        ktotal = sum(len(r) for r in doc["koChamps"])
        print(f"ko_kr: {ko_set.get('name')} — {ktotal} Korean names in koChamps")

    errs = validate(doc)
    if errs:
        print("generated doc is INVALID — not writing:")
        for e in errs:
            print("  - " + e)
        sys.exit(1)
    OUT.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n")
    total = sum(len(t) for t in tiers)
    print(f"wrote {OUT} — {total} champions across 5 tiers")
    print("NOTE: verify size[] (pool bags) and gods[] against the patch notes")


def main() -> None:
    args = sys.argv[1:]
    mode = args[0] if args else "--validate"
    if mode == "--from-cdragon":
        lang = "en_us"
        rest = args[1:]
        if rest:
            if len(rest) == 2 and rest[0] == "--lang":
                try:
                    lang = normalize_lang(rest[1])
                except ValueError as e:
                    sys.exit(str(e))
            else:
                sys.exit("usage: gen_setdata.py [--validate | --from-cdragon [--lang en_us|ko_kr]]")
        do_generate(lang)
    elif mode == "--validate":
        do_validate()
    else:
        sys.exit("usage: gen_setdata.py [--validate | --from-cdragon [--lang en_us|ko_kr]]")


if __name__ == "__main__":
    main()
