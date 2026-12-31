"""Checks that gen_setdata.validate agrees with RemoteData.validate (the Java side).
Run: python scripts/test_gen_setdata.py"""
import copy, json, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_setdata as g

base = json.loads((Path(__file__).resolve().parent.parent / "data/setdata.json").read_text())
assert g.validate(base) == [], g.validate(base)

def bad(mut, why):
    d = copy.deepcopy(base); mut(d)
    assert g.validate(d), "should reject: " + why

def good(mut, why):
    d = copy.deepcopy(base); mut(d)
    assert g.validate(d) == [], "should accept: %s -> %s" % (why, g.validate(d))

# the app accepts 6-8 tier rows when size has the same length
good(lambda d: (d["champs"].append(["X"]), d["size"].append(5)), "7 rows with matching size")
bad(lambda d: d["champs"].append(["X"]), "7 rows but size stays 6 long")
bad(lambda d: d["size"].__setitem__(3, 0), "zero pool size")
bad(lambda d: d["size"].__setitem__(3, True), "bool is not a size")
bad(lambda d: d["champs"].__setitem__(2, []), "empty tier")
bad(lambda d: d.pop("size"), "no size")
ev = {"name": "E", "champs": [[], ["A"], ["B"], ["C"], ["D"], ["E"]]}
good(lambda d: d.__setitem__("event", ev), "valid event without its own size")
bad(lambda d: d.__setitem__("event", dict(ev, champs=[[], [], ["B"], ["C"], ["D"], ["E"]])), "event with empty tier")
bad(lambda d: d.__setitem__("event", dict(ev, size=[0, 30, 25, 18, 0, 9])), "event size has a zero")
bad(lambda d: d.__setitem__("event", dict(ev, champs=ev["champs"] + [["F"]], size=[0, 30, 25, 18, 10, 9])), "event size shorter than tiers")

# ---- Hangul normalization (Korean locale must not lose Korean text) ----
assert g.norm("아칼리") == "아칼리", g.norm("아칼리")
assert g.norm("렉'사이") == "렉사이", g.norm("렉'사이")
assert g.norm("카이사 2") == "카이사2", g.norm("카이사 2")      # digits/spaces: same rule as before
assert g.norm("Kai'Sa") == "kaisa"                            # Latin unchanged
assert g.clean_name("렉'사이") == "렉사이", g.clean_name("렉'사이")
assert g.clean_name("Rek'Sai") == "RekSai"                    # case preserved
assert g.normalize_lang("ko_kr") == "ko_kr"
assert g.normalize_lang("ko-KR") == "ko_kr"
assert g.normalize_lang("en_us") == "en_us"
assert g.normalize_lang(None) == "en_us"
try:
    g.normalize_lang("fr_fr"); assert False, "should reject unsupported lang"
except ValueError:
    pass

# ---- ko_kr matching via apiName, normalized names kept ----
en_champs = [
    {"apiName": "DA_18_RekSai", "name": "Rek'Sai", "cost": 1},
    {"apiName": "DA_18_Akali", "name": "Akali", "cost": 1},
    {"apiName": "DA_18_Zoe", "name": "Zoe", "cost": 2},
    {"apiName": "DA_18_Bad", "name": "Bad", "cost": 9},      # out-of-range cost ignored
]
ko_champs = [
    {"apiName": "DA_18_Akali", "name": "아칼리", "cost": 1},
    {"apiName": "DA_18_RekSai", "name": "렉사이", "cost": 1},
    # Zoe is missing from the Korean file -> falls back to English name
]
en_rows = g.build_tiers(en_champs)
ko_rows = g.ko_tiers_from(en_champs, ko_champs)
assert en_rows[1] == ["Akali", "RekSai"], en_rows
assert ko_rows[1] == ["아칼리", "렉사이"], ko_rows
assert en_rows[2] == ["Zoe"] and ko_rows[2] == ["Zoe"], (en_rows, ko_rows)
assert all(len(a) == len(b) for a, b in zip(en_rows, ko_rows)), (en_rows, ko_rows)
assert all(not r for r in (en_rows[0], en_rows[3], en_rows[4], en_rows[5], ko_rows[0]))

# CDragon variants with the same champion name collapse to one roster entry
variants = [
    {"apiName": "DA_18_Akali_AP", "name": "Akali", "cost": 1},
    {"apiName": "DA_18_Akali_AD", "name": "Akali", "cost": 1},
    {"apiName": "DA_Lux18_Base", "name": "Lux", "cost": 5},
    {"apiName": "DA_Lux18_Coven", "name": "Lux", "cost": 5},
]
assert g.build_tiers(variants)[1] == ["Akali"]
assert g.build_tiers(variants)[5] == ["Lux"]
assert g.select_champs(variants)[1][0]["apiName"] == "DA_18_Akali_AD"   # deterministic pick

# ko_kr set picking: same set key first, else best apiName overlap, else None
sets_ko = {
    "19": {"name": "세트 19", "champions": [{"apiName": "DA_19_Elise", "name": "엘리스", "cost": 1}]},
    "18": {"name": "세트 18", "champions": ko_champs},
}
assert g.pick_localized_set(sets_ko, "18", en_champs)["name"] == "세트 18"
assert g.pick_localized_set(sets_ko, "99", en_champs)["name"] == "세트 18"   # fallback by apiName overlap
assert g.pick_localized_set({"1": {"champions": [{"apiName": "XX", "name": "엑스", "cost": 1}]}}, "18", en_champs) is None

# ---- validate: optional koChamps must stay parallel to champs ----
ko_tbl = [[] for _ in base["champs"]]
for i, row in enumerate(base["champs"]):
    ko_tbl[i] = ["한" + n for n in row]
good(lambda d: d.__setitem__("koChamps", copy.deepcopy(ko_tbl)), "koChamps parallel to champs")
bad(lambda d: d.__setitem__("koChamps", copy.deepcopy(ko_tbl[:-1])), "koChamps shorter than champs")
bad(lambda d: (d.__setitem__("koChamps", copy.deepcopy(ko_tbl)), d["koChamps"][1].pop()),
    "koChamps tier length differs from champs")
bad(lambda d: (d.__setitem__("koChamps", copy.deepcopy(ko_tbl)), d["koChamps"][1].__setitem__(0, "")),
    "koChamps empty name")
bad(lambda d: (d.__setitem__("koChamps", copy.deepcopy(ko_tbl)), d["koChamps"][1].__setitem__(0, 5)),
    "koChamps non-string name")
print("gen_setdata validator OK")
