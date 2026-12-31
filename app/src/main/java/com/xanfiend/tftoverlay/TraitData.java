package com.xanfiend.tftoverlay;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/*
 * ============================================================
 *  TRAIT DATA  --  THIS FILE CHANGES EVERY SET
 * ============================================================
 *  Format: {trait name, "N / N / N" breakpoints, short effect}
 *  Verify breakpoints and effects against Riot patch notes.
 * ============================================================
 */
public final class TraitData {

    // Set 18 "Enchanted Wilds" — breakpoints from the game data (CommunityDragon).
    public static final String[][] TRAITS = {
        // Origins
        {"Apex Predator",  "1", "Elder Dragon takes 2 slots and grants +2 Riftbeast"},
        {"Attuned",        "1", "Alune cycles moon phases; team gains Durability"},
        {"Avatar",         "1", "Lux takes on the trait of the Avatar you own"},
        {"Blackthorn",     "2 / 4 / 6", "Sacrifice the ally on the Blackthorn hex for team Health"},
        {"Blossom",        "3 / 5 / 7 / 9 / 11", "Wisps empower after combat: AD, AP and max Health"},
        {"Bounty Seeker",  "1", "Draven completes bounties for rewards"},
        {"Caustic",        "1", "Damage Shreds and Sunders enemies"},
        {"Coven",          "3 / 4 / 5 / 7", "Gather Essence from kills and losses; cash out for rewards"},
        {"Elderwood",      "3 / 5 / 7 / 9 / 11", "Placeable Elderwood plants that empower your board"},
        {"Emerald Aspect", "1", "Pair an ally with Taric for his ability bonuses"},
        {"Fae",            "2 / 4", "Pixies from damage and healing grant Fae AD and AP"},
        {"Flora Fatalis",  "1 / 2", "Takedowns grant Mana and heal the lowest ally"},
        {"Greenfather",    "1", "Ivern grows bonus hexes from seeds"},
        {"Inferno",        "2 / 3 / 5 / 7", "Damage Burns and Wounds enemies"},
        {"Lunar",          "2 / 3 / 4 / 5", "AS and AP for Lunar units and adjacent allies"},
        {"Monolith",       "1", "Armor and MR for each enemy targeting it"},
        {"Old Growth",     "1", "Permanent max Health from nearby enemy deaths"},
        {"Primal",         "2 / 4", "Choose one of four Primal Blessings"},
        {"Riftbeast",      "3 / 5 / 7 / 10", "Alpha Mark buffs; shops get overrun with Riftbeasts"},
        {"Rival",          "1 / 2", "Rivals collect takedowns; only one can be active"},
        {"Solar",          "3", "Max-Health shield and bonus magic damage; scales with 3-stars"},
        {"Sprykin",        "3 / 5 / 7", "The Big Furry Friend carries a Sprykin rider"},
        {"Thornmaiden",    "1", "Team Durability, more with Zyra plants alive"},
        // Classes
        {"Adaptor",        "2 / 3 / 4", "Gain AD or AP, whichever is higher; abilities adapt"},
        {"Brawler",        "2 / 4 / 6", "Max Health for the team; Brawlers gain more"},
        {"Defender",       "2 / 4 / 6", "Armor and MR for the team; Defenders gain more"},
        {"Executioner",    "2 / 3 / 4", "Crit chance; enemies bleed true damage at higher tiers"},
        {"Hunter",         "2 / 3 / 4 / 5", "AD; Damage Amp when sticking to one target"},
        {"Invoker",        "2 / 3 / 4 / 5", "Team Mana Regen; Invokers gain more"},
        {"Juggernaut",     "2 / 4 / 6", "Team Durability; Juggernauts gain more"},
        {"Rapidfire",      "2 / 3 / 4 / 5", "Team AS; Rapidfire units stack more per attack"},
        {"Ravager",        "2 / 4 / 6", "Omnivamp and bonus damage vs low-Health enemies"},
        {"Spellweaver",    "2 / 4 / 6", "Team AP; Spellweavers gain more per cast"},
        {"Summoner",       "2 / 3", "Empowers each Summoner's summons"},
        {"Vanguard",       "2 / 4 / 6", "Max-Health shield at combat start and below half Health"},
    };

    // Korean trait names, keyed by the English trait name in TRAITS above.
    // Verified against live CommunityDragon ko_kr.json Set 18: each English
    // trait matched to its CDragon trait by name, then its Korean name taken
    // from the same apiName (DA_18_Hunter -> 사냥꾼, DA_18_Slayer/Ravager -> 약탈자).
    // No entry is translated by hand. ScreenScanner matches Korean OCR text
    // against these aliases and reports the canonical English trait name.
    public static final Map<String, String> KO_NAMES;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Apex Predator",  "최상위 포식자");
        m.put("Attuned",        "조율");
        m.put("Avatar",         "화신");
        m.put("Blackthorn",     "검은 가시");
        m.put("Blossom",        "개화");
        m.put("Bounty Seeker",  "현상금 추적자");
        m.put("Caustic",        "부식");
        m.put("Coven",          "악의 여단");
        m.put("Elderwood",      "나무정령");
        m.put("Emerald Aspect", "에메랄드 성위");
        m.put("Fae",            "요정");
        m.put("Flora Fatalis",  "치명적인 꽃");
        m.put("Greenfather",    "자연의 아버지");
        m.put("Inferno",        "지옥불");
        m.put("Lunar",          "달빛");
        m.put("Monolith",       "거석");
        m.put("Old Growth",     "고목");
        m.put("Primal",         "원시");
        m.put("Riftbeast",      "협곡야수");
        m.put("Rival",          "경쟁자");
        m.put("Solar",          "햇빛");
        m.put("Sprykin",        "날렵이");
        m.put("Thornmaiden",    "가시의 여인");
        m.put("Adaptor",        "적응가");
        m.put("Brawler",        "싸움꾼");
        m.put("Defender",       "엄호대");
        m.put("Executioner",    "처형자");
        m.put("Hunter",         "사냥꾼");
        m.put("Invoker",        "기원자");
        m.put("Juggernaut",     "전쟁기계");
        m.put("Rapidfire",      "속사포");
        m.put("Ravager",        "약탈자");
        m.put("Spellweaver",    "주문술사");
        m.put("Summoner",       "소환사");
        m.put("Vanguard",       "선봉대");
        KO_NAMES = Collections.unmodifiableMap(m);
    }

    /** Korean alias for an English trait name, or null when none is verified. */
    public static String koName(String englishName){
        return englishName == null ? null : KO_NAMES.get(englishName);
    }

    private TraitData() {}
}
