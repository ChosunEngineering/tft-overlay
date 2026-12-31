#!/usr/bin/env python3
"""Generate / validate data/setdata.json — the remote set data the app pulls on
launch (see RemoteData.java) so a new TFT set works without a new APK.

Two modes:

  gen_setdata.py --validate          (default)
      Check data/setdata.json against the same structural rules RemoteData
      enforces (6-8 champ rows, tiers 1-5 non-empty, matching size row with
      positive bag sizes, a setName, optional koChamps / unlockable tables
      parallel to champs, no duplicate champion keys), PLUS the strict Set 19
      checks: 94 champions, the 7-cost bucket (tier 6 empty, tier 7 = 4 units,
      bag size 9), 50 traits' roster counts, both Akali variants, and the
      verified 32-champion unlockable table. Run this before committing — a
      payload that fails here would be rejected by the app and silently keep
      stale data.

  gen_setdata.py --from-cdragon [--lang en_us|ko_kr]
      Rebuild the champ table from CommunityDragon's TFT data (same source and
      set-picking heuristic as the old icon fetcher). CDragon does NOT publish
      pool-bag sizes, the 7-cost upgrade of the four unlock-only units, the
      unlockable flags, or the set's god list, so those come from the verified
      Set 19 constants below. `--lang ko_kr` also fetches CommunityDragon's
      ko_kr.json and adds a "koChamps" table aligned index-for-index with
      "champs" through CDragon's stable apiName. "champs" stays the canonical
      English table, and older app builds ignore unknown fields.

Set 19 (Prismatic Tour) verified data sources (checked 2027-01-01 KST):
  - CommunityDragon latest en_us.json / ko_kr.json (2026-12-31 15:55 UTC):
    sets["19"].champions = 94 entries incl. DA_AkaliKDA19 + DA_Akali_TrueDamage19;
    sets["19"].traits = 50. CDragon lists the four 7-cost units with cost 5.
  - Riot patch 19.1 notes (2026-12-01): "units above 5 gold ... have the same
    unit pool sizes (9 for Legendary units)"; XP 7->8 = 60.
  - MetaTFT shop-odds / pool table (patch 19.2): bags 30/25/18/10/9 + 9 for
    7-cost; 4 seven-costs = Baron Nashor, Rakan, Smeech, Sona; unlockable counts
    by tier 1/5/2/9/11/4.
  - TFTAcademy / TFTAnalytics / TFTFlow XP tables (Set 19): 2/2/6/10/20/36/60/68/68.
  - Unlockable list (32): MetaTFT.cc Set 19 unlock checklist (live) plus the
    Mobalytics / Blitz / SenseOS / TFTSense unlock guides, all naming the same
    32 units — Kobuko; Ashe, Lulu, Samira, Seraphine, Tristana; Evelynn, Tibbers;
    Alistar, Alune, Jinx, Kayle, Thresh, Vayne, Wukong, Yasuo, Zac; Akali (K/DA),
    Akali (True Damage), Aphelios, Gwen, Janna, Lee Sin, Mordekaiser, Pyke,
    Taliyah, Teemo, Vladimir; Baron Nashor, Rakan, Smeech, Sona.
    Riot's overview confirms 94 units with 32 locked behind quests. CDragon
    itself carries no unlockable flag, so this list is pinned by apiName here.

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

# ---------------------------------------------------------------------------
# Set 19 "Prismatic Tour" verified constants (see module docstring for sources)
# ---------------------------------------------------------------------------
SET19_KEY = "19"
SET19_SET_NAME = "Set 19 - Prismatic Tour"
SET19_PATCH = "19.2"
# index 0 unused, 1-5 cost bags, index 6 unused (no 6-cost), index 7 = 7-cost bag
SET19_SIZE = [0, 30, 25, 18, 10, 9, 0, 9]
SET19_TIER_COUNTS = {1: 15, 2: 18, 3: 16, 4: 22, 5: 19, 7: 4}

# CDragon lists the four unlock-only 7-cost units with cost 5. Riot 19.1 notes
# and MetaTFT/TFTAcademy/etc. agree these four are the 7-cost tier (bag 9 each).
SET19_SEVEN_COST_API = {
    "DA_BaronNashor19",
    "DA_Rakan19",
    "DA_Smeech19",
    "DA_Sona19",
}

# Two distinct Set 19 units share the display name "Akali" (and "아칼리"):
# DA_AkaliKDA19 (K/DA, ADReaper) and DA_Akali_TrueDamage19 (True Damage,
# Freestyle, APFighter). Both are kept as separate roster entries with a unique
# canonical key; without this the name-based dedupe collapses them to 93 units.
SET19_DISPLAY = {
    "DA_AkaliKDA19": "Akali (K/DA)",
    "DA_Akali_TrueDamage19": "Akali (True Damage)",
}
SET19_DISTINCT_API = set(SET19_DISPLAY)

# Verified 32 unlockable champions (apiName -> tier), counted by unlock tier:
# 1-cost 1 / 2-cost 5 / 3-cost 2 / 4-cost 9 / 5-cost 11 / 7-cost 4 = 32.
SET19_UNLOCKABLE_API = {
    "DA_Kobuko19",
    "DA_Ashe19", "DA_Lulu19", "DA_Samira19", "DA_Seraphine19_Indie", "DA_Tristana19",
    "DA_Evelynn19", "DA_Tibbers19",
    "DA_Alistar19", "DA_Alune19", "DA_Jinx19", "DA_Kayle19", "DA_Thresh19",
    "DA_Vayne19", "DA_Wukong19", "DA_Yasuo19", "DA_Zac19",
    "DA_AkaliKDA19", "DA_Akali_TrueDamage19", "DA_Aphelios19", "DA_Gwen19",
    "DA_Janna19", "DA_LeeSin19", "DA_Mordekaiser19", "DA_Pyke19", "DA_Taliyah19",
    "DA_Teemo19", "DA_Vladimir19",
    "DA_BaronNashor19", "DA_Rakan19", "DA_Smeech19", "DA_Sona19",
}
SET19_UNLOCKABLE_COUNTS = {1: 1, 2: 5, 3: 2, 4: 9, 5: 11, 7: 4}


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
    return re.findall(rf'"([^"\\]*(?:\\.[^"\\]*)*)"', m.group(1))


def _valid_cost(c) -> bool:
    cost = c.get("cost") if isinstance(c, dict) else None
    return isinstance(cost, int) and not isinstance(cost, bool) and 1 <= cost <= 5


def _is_playable(c) -> bool:
    """Shop-playable champion: valid CDragon cost 1-5, a non-empty name and >= 1 trait.

    Live CDragon also lists summon/PvE mini units with no traits; every real
    Set 18 / Set 19 shop champion carries at least one trait."""
    return (_valid_cost(c) and bool(clean_name(c.get("name", "")))
            and not (isinstance(c.get("traits"), list) and len(c.get("traits")) == 0))


def _display_name(c) -> str:
    """Canonical roster name for a CDragon champion entry."""
    api = c.get("apiName") or ""
    if api in SET19_DISPLAY:
        return SET19_DISPLAY[api]
    return clean_name(c.get("name", ""))


def _cost_of(c) -> int:
    """Roster cost: CDragon's cost, with the four Set 19 7-cost units lifted to tier 7."""
    if (c.get("apiName") or "") in SET19_SEVEN_COST_API:
        return 7
    return c["cost"]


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
    """Pick the playable champion entries of a CDragon set into the 8-row table
    (index 0 unused, 1-5 cost tiers, index 6 unused, index 7 = 7-cost tier).
    One entry per champion name, EXCEPT the verified Set 19 same-name variants
    (Akali K/DA + Akali True Damage), which are kept apart by apiName so both
    stay on the 94-champion roster. Other duplicate CDragon entries (form/role
    variants of the same champion) still collapse to the lexicographically
    first apiName so a champion is never double-counted in the pool."""
    chosen: dict[str, dict] = {}
    for c in champions or []:
        if not isinstance(c, dict):
            continue
        if not _is_playable(c):
            continue
        api = c.get("apiName") or ""
        name = _display_name(c)
        if not name:
            continue
        key = ("api:" + api) if api in SET19_DISTINCT_API else norm(name)
        prev = chosen.get(key)
        if prev is None or api < (prev.get("apiName") or ""):
            copy = dict(c)
            copy["cost"] = _cost_of(c)
            chosen[key] = copy
    tiers: list[list[dict]] = [[] for _ in range(8)]
    for c in chosen.values():
        tiers[c["cost"]].append(c)
    for t in tiers:
        t.sort(key=_display_name)
    return tiers


def build_tiers(champions) -> list[list[str]]:
    """Group CDragon champion dicts into the 8-row table (index 0 unused)."""
    return [[_display_name(c) for c in row] for row in select_champs(champions)]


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
    out: list[list[str]] = [[] for _ in range(8)]
    for cost, row in enumerate(select_champs(en_champs)):
        out[cost] = [ko_by_api.get(c.get("apiName"), _display_name(c)) for c in row]
    return out


def unlockable_tiers_from(en_champs) -> list[list[bool]]:
    """Parallel boolean rows marking the verified 32 Set 19 unlockables (true =
    locked behind a quest at game start, joins the shared pool only when
    unlocked). Alignment follows the same select_champs() rows as champs."""
    out: list[list[bool]] = [[] for _ in range(8)]
    for cost, row in enumerate(select_champs(en_champs)):
        out[cost] = [(c.get("apiName") or "") in SET19_UNLOCKABLE_API for c in row]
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


def _unlock_rows_ok(rows, champs) -> bool:
    if not isinstance(rows, list) or not isinstance(champs, list) or len(rows) != len(champs):
        return False
    for i, row in enumerate(rows):
        base = champs[i] if isinstance(champs[i], list) else None
        if not isinstance(row, list) or base is None or len(row) != len(base):
            return False
        if any(not isinstance(x, bool) for x in row):
            return False
    return True


def validate(doc: dict) -> list[str]:
    """Generic structural check mirroring RemoteData.validate(). Returns [] when valid."""
    errs = []
    if not doc.get("setName"):
        errs.append("missing setName")
    champs = doc.get("champs")
    errs += _tier_errs(champs, "")
    size = doc.get("size")
    if not isinstance(size, list) or not isinstance(champs, list) or len(size) != len(champs):
        errs.append("size must be an array as long as champs (index 0 + one entry per cost tier)")
    elif not all(_is_pos_int(n) for n in size[1:6]):
        errs.append("size[1..5] must be positive integers (the app rejects the file otherwise)")
    elif isinstance(champs, list):
        for c in range(6, len(champs)):
            row = champs[c]
            if isinstance(row, list) and row:
                if not _is_pos_int(size[c]):
                    errs.append(f"size[{c}] must be a positive integer for a non-empty cost-{c} tier")
            elif not (isinstance(size[c], int) and not isinstance(size[c], bool) and size[c] >= 0):
                errs.append(f"size[{c}] must be a non-negative integer")

    # Champion names must be non-empty strings with a unique matchable key:
    # a duplicate would make Pool.costOf / canonicalChamp / OCR ambiguous.
    if isinstance(champs, list):
        seen: dict[str, str] = {}
        for c, row in enumerate(champs):
            if not isinstance(row, list):
                continue
            for n in row:
                if not isinstance(n, str) or not n.strip():
                    errs.append(f"champs[{c}] entries must be non-empty strings")
                    continue
                k = norm(n)
                if not k:
                    errs.append(f"champs[{c}] entry {n!r} has no matchable characters")
                elif k in seen:
                    errs.append(f"duplicate champion key {k!r} ({seen[k]!r} and {n!r})")
                else:
                    seen[k] = n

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

    # Optional unlockable table: boolean rows mirroring champs index-for-index.
    u = doc.get("unlockable")
    if u is not None and not _unlock_rows_ok(u, champs):
        errs.append("unlockable must mirror champs with boolean entries (true = unlockable)")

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


def validate_set19(doc: dict) -> list[str]:
    """Strict Set 19 (Prismatic Tour) check on top of validate(): 94 champions in
    8 rows, empty 6-cost row, 4 seven-costs with bag 9, parallel 94-name koChamps,
    both Akali variants, and the verified 32-champion unlockable table."""
    errs = validate(doc)
    champs = doc.get("champs")
    if not isinstance(champs, list) or len(champs) != 8:
        return errs + ["Set 19 roster must be 8 rows (index 0 + 5 cost tiers + empty 6 + 7-cost tier)"]
    if champs[6]:
        errs.append("Set 19 has no 6-cost tier: champs[6] must be empty")
    counts = {c: len(champs[c]) for c in range(1, 8) if champs[c]}
    if counts != SET19_TIER_COUNTS:
        errs.append(f"Set 19 tier counts {counts} != {SET19_TIER_COUNTS}")
    total = sum(len(r) for r in champs if isinstance(r, list))
    if total != 94:
        errs.append(f"Set 19 must have 94 champions, got {total}")
    if doc.get("size") != SET19_SIZE:
        errs.append(f"Set 19 size must be {SET19_SIZE}, got {doc.get('size')}")
    kc = doc.get("koChamps")
    if kc is None:
        errs.append("Set 19 requires koChamps (one Korean name per champion, 94 total)")
    elif isinstance(kc, list) and sum(len(r) for r in kc if isinstance(r, list)) != 94:
        errs.append("Set 19 koChamps must cover all 94 champions")
    names5 = champs[5] if len(champs) > 5 and isinstance(champs[5], list) else []
    for a in ("Akali (K/DA)", "Akali (True Damage)"):
        if a not in names5:
            errs.append(f"Set 19 roster must include {a!r}")
    u = doc.get("unlockable")
    if u is None:
        errs.append("Set 19 payload must carry the verified unlockable table")
    elif _unlock_rows_ok(u, champs):
        n = sum(1 for row in u for x in row if x)
        if n != len(SET19_UNLOCKABLE_API):
            errs.append(f"Set 19 unlockable count {n} != {len(SET19_UNLOCKABLE_API)}")
        for c, exp in SET19_UNLOCKABLE_COUNTS.items():
            got = sum(1 for x in u[c] if x)
            if got != exp:
                errs.append(f"Set 19 unlockable count in cost-{c} tier {got} != {exp}")
    return errs


def do_validate() -> None:
    if not OUT.exists():
        sys.exit(f"{OUT} does not exist")
    doc = json.loads(OUT.read_text())
    errs = validate_set19(doc)
    if errs:
        print("INVALID:")
        for e in errs:
            print("  - " + e)
        sys.exit(1)
    total = sum(len(t) for t in doc["champs"])
    unlock = sum(1 for row in doc.get("unlockable", []) for x in row if x)
    print(f"OK: {doc['setName']} — {total} champions, sizes {doc['size'][1:]}, unlockable {unlock}")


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
    is_set19 = best_key == SET19_KEY
    doc = {
        "version": 1,
        "setName": SET19_SET_NAME if is_set19 else (prev.get("setName") or best_set.get("name") or best_key),
        "patch": SET19_PATCH if is_set19 else prev.get("patch", ""),
        # CDragon has neither bag sizes nor the god list — verified Set 19 values
        # for Set 19, otherwise carry the current ones.
        "size": SET19_SIZE if is_set19 else prev.get("size", [0, 30, 25, 18, 10, 9]),
        "gods": [] if is_set19 else prev.get("gods", []),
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

    if is_set19:
        doc["unlockable"] = unlockable_tiers_from(en_champs)
        utotal = sum(1 for r in doc["unlockable"] for x in r if x)
        print(f"unlockable: {utotal} verified Set 19 unlockables")

    errs = validate_set19(doc) if is_set19 else validate(doc)
    if errs:
        print("generated doc is INVALID — not writing:")
        for e in errs:
            print("  - " + e)
        sys.exit(1)
    OUT.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n")
    total = sum(len(t) for t in tiers)
    print(f"wrote {OUT} — {total} champions across {len(tiers)} rows")
    if not is_set19:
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
