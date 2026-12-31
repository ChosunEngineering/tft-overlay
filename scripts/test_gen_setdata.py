"""Checks that gen_setdata.validate / validate_set19 match the Set 19 schema the
Java side (RemoteData + SetData) enforces, and locks the verified Set 19 facts.
Run: python3 scripts/test_gen_setdata.py"""
import copy, json, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_setdata as g

base = json.loads((Path(__file__).resolve().parent.parent / "data/setdata.json").read_text())
assert g.validate(base) == [], g.validate(base)
assert g.validate_set19(base) == [], g.validate_set19(base)


def bad(mut, why):
    d = copy.deepcopy(base); mut(d)
    assert g.validate(d), "should reject: " + why


def bad19(mut, why):
    d = copy.deepcopy(base); mut(d)
    assert g.validate_set19(d), "should reject Set 19: " + why


def good(mut, why):
    d = copy.deepcopy(base); mut(d)
    assert g.validate_set19(d) == [], "should accept: %s -> %s" % (why, g.validate_set19(d))


# ---- generic shape (mirrors RemoteData.validate) ----
bad(lambda d: d["size"].__setitem__(3, 0), "zero pool size")
bad(lambda d: d["size"].__setitem__(3, True), "bool is not a size")
bad(lambda d: d["champs"].__setitem__(2, []), "empty tier")
bad(lambda d: d.pop("size"), "no size")
bad(lambda d: d.pop("setName"), "no setName")
bad(lambda d: d["champs"].__setitem__(1, [5]), "non-string champion")
bad(lambda d: d["champs"].__setitem__(1, ["   "]), "blank champion")
bad(lambda d: d["champs"].append(["X"]), "9 rows (app accepts at most 8)")
bad(lambda d: d["champs"].append(["X"]) or d["size"].append(5), "size matches but 9 rows")

# ---- Set 19 roster facts ----
assert base["setName"] == "Set 19 - Prismatic Tour"
assert base["patch"] == "19.2"
assert len(base["champs"]) == 8
assert base["champs"][6] == [], "index 6 (6-cost) must stay empty"
assert [len(r) for r in base["champs"]] == [0, 15, 18, 16, 22, 19, 0, 4]
assert sum(len(r) for r in base["champs"]) == 94
assert base["size"] == [0, 30, 25, 18, 10, 9, 0, 9]
assert base["champs"][7] == ["BaronNashor", "Rakan", "Smeech", "Sona"]
assert "Akali (K/DA)" in base["champs"][5]
assert "Akali (True Damage)" in base["champs"][5]

# every normalized canonical key is unique (the two Akalis are distinct keys)
keys = [g.norm(n) for row in base["champs"] for n in row]
assert len(keys) == len(set(keys)) == 94, "duplicate champion key"

bad19(lambda d: d["champs"][7].pop(), "only 3 seven-costs")
bad19(lambda d: d["champs"][6].extend(["FakeSix"]), "non-empty 6-cost row")
bad19(lambda d: d["champs"].__setitem__(7, []), "missing 7-cost tier")
bad19(lambda d: d["size"].__setitem__(7, 0), "7-cost tier needs a positive bag size")
bad19(lambda d: d["size"].__setitem__(6, 5), "wrong Set 19 size row")
bad19(lambda d: d["champs"][5].__setitem__(1, "Akali (K/DA)"), "collapsed Akali duplicate key")
bad19(lambda d: d["champs"][5].remove("Akali (K/DA)"), "missing Akali (K/DA)")
bad19(lambda d: d["champs"][1].append("ExtraOneCost"), "95 champions / tier counts off")

# 7-cost entries moved back to the 5-cost row must be rejected (tier counts off)
def move_seven_to_five(d):
    d["champs"][5].extend(d["champs"][7]); d["champs"][5].sort()
    d["champs"][7] = []
    d["size"][7] = 0
bad19(move_seven_to_five, "7-costs folded into 5-cost")

# a 6-row Set 18 style payload still passes the GENERIC validator (app stays generic)
s18 = {
    "setName": "Set 18 - Enchanted Wilds", "patch": "",
    "size": [0, 30, 25, 18, 10, 9], "gods": [],
    "champs": [[], ["A"], ["B"], ["C"], ["D"], ["E"]],
}
assert g.validate(s18) == [], g.validate(s18)
assert g.validate_set19(s18), "Set 19 strict check must reject a 6-row Set 18 payload"

# ---- event block rules (unchanged generic guard) ----
ev = {"name": "E", "champs": [[], ["A"], ["B"], ["C"], ["D"], ["E"]]}
d = copy.deepcopy(base); d["event"] = ev
assert g.validate(d) == [], g.validate(d)
d = copy.deepcopy(base); d["event"] = dict(ev, champs=[[], [], ["B"], ["C"], ["D"], ["E"]])
assert g.validate(d), "event with empty tier"
d = copy.deepcopy(base); d["event"] = dict(ev, size=[0, 30, 25, 18, 0, 9])
assert g.validate(d), "event size has a zero"
d = copy.deepcopy(base); d["event"] = dict(ev, champs=ev["champs"] + [["F"]], size=[0, 30, 25, 18, 10, 9])
assert g.validate(d), "event size shorter than tiers"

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
assert len(en_rows) == 8 and len(ko_rows) == 8
assert en_rows[1] == ["Akali", "RekSai"], en_rows
assert ko_rows[1] == ["아칼리", "렉사이"], ko_rows
assert en_rows[2] == ["Zoe"] and ko_rows[2] == ["Zoe"], (en_rows, ko_rows)
assert all(len(a) == len(b) for a, b in zip(en_rows, ko_rows)), (en_rows, ko_rows)
assert all(not r for r in (en_rows[0], en_rows[3], en_rows[4], en_rows[5], en_rows[6], en_rows[7], ko_rows[0]))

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

# ---- Set 19 two Akali variants stay distinct; 7-costs lifted to row 7 ----
s19_like = [
    {"apiName": "DA_AkaliKDA19", "name": "Akali", "cost": 5, "traits": ["K/DA"]},
    {"apiName": "DA_Akali_TrueDamage19", "name": "Akali", "cost": 5, "traits": ["True Damage", "Freestyle"]},
    {"apiName": "DA_BaronNashor19", "name": "Baron Nashor", "cost": 5, "traits": ["One Monster Band"]},
    {"apiName": "DA_Rakan19", "name": "Rakan", "cost": 5, "traits": ["Boy Band", "Choreographer"]},
    {"apiName": "DA_Smeech19", "name": "Smeech", "cost": 5, "traits": ["Jazz", "Slayer"]},
    {"apiName": "DA_Sona19", "name": "Sona", "cost": 5, "traits": ["Producer", "Collab"]},
    {"apiName": "DA_Vi19", "name": "Vi", "cost": 5, "traits": ["EDM", "Juggernaut"]},
    {"apiName": "DA_Kobuko19", "name": "Kobuko", "cost": 1, "traits": ["Hyperpop", "Frontman"]},
]
t19 = g.build_tiers(s19_like)
assert t19[5] == ["Akali (K/DA)", "Akali (True Damage)", "Vi"], t19[5]
assert t19[7] == ["BaronNashor", "Rakan", "Smeech", "Sona"], t19[7]
assert t19[1] == ["Kobuko"] and t19[6] == []
ko19 = g.ko_tiers_from(s19_like, [
    {"apiName": "DA_AkaliKDA19", "name": "아칼리"},
    {"apiName": "DA_Akali_TrueDamage19", "name": "아칼리"},
    {"apiName": "DA_Kobuko19", "name": "코부코"},
])
assert ko19[5] == ["아칼리", "아칼리", "Vi"]   # missing Korean falls back to English
assert ko19[7] == ["BaronNashor", "Rakan", "Smeech", "Sona"]
u19 = g.unlockable_tiers_from(s19_like)
assert len(u19) == 8 and u19[6] == []
# every 7-cost, both Akalis and Kobuko are in the verified unlockable set; Vi is not
assert u19[7] == [True, True, True, True]
assert u19[5] == [True, True, False]
assert u19[1] == [True]
# the generator's unlockable constants must line up with the committed payload
assert len(g.SET19_UNLOCKABLE_API) == 32
assert len(g.SET19_UNLOCKABLE_API & {c["apiName"] for c in s19_like}) == 7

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
bad19(lambda d: d.pop("koChamps"), "Set 19 requires koChamps")

# ---- optional unlockable table (boolean rows mirroring champs) ----
un_tbl = [[] for _ in base["champs"]]
for i, row in enumerate(base["champs"]):
    un_tbl[i] = [False] * len(row)
good(lambda d: d.__setitem__("unlockable", copy.deepcopy(base["unlockable"])), "unlockable parallel")
bad(lambda d: d.__setitem__("unlockable", copy.deepcopy(base["unlockable"][:-1])), "unlockable shorter than champs")
bad(lambda d: d["unlockable"][1].__setitem__(0, 1), "unlockable non-bool entry")
bad(lambda d: d["unlockable"][1].pop(), "unlockable row length differs")
bad19(lambda d: d["unlockable"][1].__setitem__(0, True), "unlockable count off (33)")
bad19(lambda d: d.pop("unlockable"), "Set 19 requires the verified unlockable table")
# generic validator tolerates a payload with no unlockable block at all
d = copy.deepcopy(base); d.pop("unlockable")
assert g.validate(d) == [], g.validate(d)
assert g.validate_set19(d), "strict Set 19 still wants the table"

# ---- Set 18 playable filter: traitless PvE/summon mini units are dropped ----
mini = [
    {"apiName": "DA_18_CrimsonRaptor_Mini", "name": "Tiny Beak", "cost": 1, "traits": []},
    {"apiName": "DA_18_AzirSoldier", "name": "Azir", "cost": 1, "traits": []},
    {"apiName": "DA_18_Azir", "name": "Azir", "cost": 3, "traits": ["Blackthorn"]},
    {"apiName": "DA_18_Akali_AD", "name": "Akali", "cost": 1, "traits": ["Inferno"]},
]
mt = g.build_tiers(mini)
assert mt[1] == ["Akali"], mt                 # Tiny Beak / Azir summon excluded
assert mt[3] == ["Azir"], mt                  # real Azir (cost 3) kept
assert all("Tiny Beak" not in row for row in mt)

# ---- preserve_spelling keeps existing key casing ----
prev = [[], ["Akali"], ["Leblanc"], ["Khazix", "Kogmaw"], [], [], [], []]
fresh = [[], ["Akali"], ["LeBlanc"], ["KhaZix", "KogMaw"], [], [], [], []]
assert g.preserve_spelling(fresh, prev) == prev
assert g.preserve_spelling([[], ["NewChamp"], ["LeBlanc"], ["KogMaw"], [], [], [], []], prev)[1] == ["NewChamp"]
assert g.preserve_spelling([[], ["NewChamp"], ["LeBlanc"], ["KogMaw"], [], [], [], []], prev)[2] == ["Leblanc"]

# ---- committed data/setdata.json carries complete parallel koChamps + unlockable ----
assert "koChamps" in base and "unlockable" in base
assert [len(r) for r in base["koChamps"]] == [len(r) for r in base["champs"]]
assert [len(r) for r in base["unlockable"]] == [len(r) for r in base["champs"]]
assert sum(len(r) for r in base["koChamps"]) == 94
pairs = {en: ko for er, kr in zip(base["champs"], base["koChamps"]) for en, ko in zip(er, kr)}
assert len(pairs) == 94, "both Akali keys must map to distinct Korean cells"
assert pairs["Elise"] == "엘리스" and pairs["KaiSa"] == "카이사", pairs
assert pairs["BaronNashor"] == "내셔남작" and pairs["Sona"] == "소나", pairs
assert pairs["Akali (K/DA)"] == "아칼리" and pairs["Akali (True Damage)"] == "아칼리", pairs
assert all(k.strip() for k in pairs.values())
unlock_pairs = {en: u for er, ur in zip(base["champs"], base["unlockable"]) for en, u in zip(er, ur)}
assert sum(1 for v in unlock_pairs.values() if v) == 32
assert unlock_pairs["Kobuko"] and unlock_pairs["Ashe"] and unlock_pairs["Tibbers"]
assert unlock_pairs["Akali (K/DA)"] and unlock_pairs["Akali (True Damage)"]
assert unlock_pairs["BaronNashor"] and unlock_pairs["Sona"]
assert unlock_pairs["Gwen"] and unlock_pairs["Teemo"] and unlock_pairs["Jinx"]
assert not unlock_pairs["Elise"] and not unlock_pairs["Vi"] and not unlock_pairs["Ahri"]
print("gen_setdata validator OK")
