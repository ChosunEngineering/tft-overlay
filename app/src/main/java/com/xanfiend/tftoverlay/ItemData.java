package com.xanfiend.tftoverlay;

/*
 * ============================================================
 *  ITEM DATA  --  update when Riot changes the item matrix
 * ============================================================
 *  Components are indexed 1-10 (index 0 unused).
 *  COMBOS[i][j] = full item name; matrix is symmetric.
 *  Spatula (7) and Frying Pan (10) make set-specific emblems.
 *
 *  Set 19 matrix, read 2026-12-31. Two sources list the same 55 recipes:
 *    mobalytics.gg/tft/set19/items/combined   (English)
 *    seemeta.com/ko/tft/set-19/items          (Korean names)
 * ============================================================
 */
public final class ItemData {

    public static final String[] COMPONENTS = {
        "",                 // 0 unused
        "B.F. Sword",       // 1
        "Chain Vest",       // 2
        "Giant's Belt",     // 3
        "Needlessly Large Rod", // 4
        "Recurve Bow",      // 5
        "Sparring Gloves",  // 6
        "Spatula",          // 7
        "Tear of the Goddess", // 8
        "Negatron Cloak",   // 9
        "Frying Pan"        // 10
    };
    static final String[] COMPONENTS_KO = {"","B.F. 대검","쇠사슬 조끼","거인의 허리띠","쓸데없이 큰 지팡이",
        "곡궁","연습용 장갑","뒤집개","여신의 눈물","음전자 망토","프라이팬"};

    // Short display names for the item-builder chips
    public static final String[] COMPONENT_SHORT = {
        "", "B.F.", "Vest", "Belt", "Rod", "Bow", "Gloves", "Spatula", "Tear", "Cloak", "Pan"
    };
    static final String[] COMPONENT_SHORT_KO = {"","대검","조끼","허리띠","지팡이","곡궁","장갑","뒤집개","눈물","망토","프라이팬"};

    static String component(int i){ return Loc.t(COMPONENTS[i], COMPONENTS_KO[i]); }
    static String shortName(int i){ return Loc.t(COMPONENT_SHORT[i], COMPONENT_SHORT_KO[i]); }

    public static final String[][] COMBOS = new String[11][11];
    private static final java.util.Map<String,String> KO = new java.util.HashMap<>();
    /** The item name the player sees. */
    static String label(String item){ String k = Loc.ko() ? KO.get(item) : null; return k == null ? item : k; }

    /** "Sword + Gloves": what the player has to collect for an item, "" when unknown. */
    static String recipe(String item){
        for(int i=1;i<COMBOS.length;i++) for(int j=i;j<COMBOS.length;j++)
            if(item.equals(COMBOS[i][j])) return shortName(i)+" + "+shortName(j);
        return "";
    }

    static {
        set(1, 1, "Deathblade", "죽음의 검");
        set(1, 2, "Edge of Night", "밤의 끝자락");
        set(1, 3, "Sterak's Gage", "스테락의 도전");
        set(1, 4, "Hextech Gunblade", "마법공학 총검");
        set(1, 5, "Giant Slayer", "거인 학살자");
        set(1, 6, "Infinity Edge", "무한의 대검");
        set(1, 7, "Pentakill Emblem", "펜타킬 상징");
        set(1, 8, "Spear of Shojin", "쇼진의 창");
        set(1, 9, "Bloodthirster", "피바라기");
        set(1, 10, "Hitmaker Emblem", "스타 제조기 상징");
        set(2, 2, "Bramble Vest", "덤불 조끼");
        set(2, 3, "Sunfire Cape", "태양불꽃 망토");
        set(2, 4, "Crownguard", "크라운가드");
        set(2, 5, "Titan's Resolve", "거인의 결의");
        set(2, 6, "Steadfast Heart", "굳건한 심장");
        set(2, 7, "Heartsteel Emblem", "HEARTSTEEL 상징");
        set(2, 8, "Protector's Vow", "수호자의 맹세");
        set(2, 9, "Gargoyle Stoneplate", "가고일 돌갑옷");
        set(2, 10, "Bodyguard Emblem", "경호대 상징");
        set(3, 3, "Warmog's Armor", "워모그의 갑옷");
        set(3, 4, "Morellonomicon", "모렐로노미콘");
        set(3, 5, "Nashor's Tooth", "내셔의 이빨");
        set(3, 6, "Striker's Flail", "타격대의 철퇴");
        set(3, 7, "Illbeats Emblem", "일류 비트 상징");
        set(3, 8, "Spirit Visage", "정령의 형상");
        set(3, 9, "Evenshroud", "저녁갑주");
        set(3, 10, "Frontman Emblem", "프론트맨 상징");
        set(4, 4, "Rabadon's Deathcap", "라바돈의 죽음모자");
        set(4, 5, "Guinsoo's Rageblade", "구인수의 격노검");
        set(4, 6, "Jeweled Gauntlet", "보석 건틀릿");
        set(4, 7, "K/DA Emblem", "K/DA 상징");
        set(4, 8, "Archangel's Staff", "대천사의 지팡이");
        set(4, 9, "Ionic Spark", "이온 충격기");
        set(4, 10, "Arcanist Emblem", "비전 마법사 상징");
        set(5, 5, "Red Buff", "붉은 덩굴정령");
        set(5, 6, "Last Whisper", "최후의 속삭임");
        set(5, 7, "Classical Emblem", "클래식 상징");
        set(5, 8, "Void Staff", "공허의 지팡이");
        set(5, 9, "Kraken's Fury", "크라켄의 분노");
        set(5, 10, "Swiftstriker Emblem", "신속타격대 상징");
        set(6, 6, "Thief's Gloves", "도적의 장갑");
        set(6, 7, "Rock Emblem", "락 상징");
        set(6, 8, "Hand of Justice", "정의의 손길");
        set(6, 9, "Quicksilver", "수은");
        set(6, 10, "Renegade Emblem", "무법자 상징");
        set(7, 7, "Tactician's Crown", "전략가의 왕관");
        set(7, 8, "Beach Pop Emblem", "비치 팝 상징");
        set(7, 9, "Ionic Spark Emblem", "Ionic Spark 상징");
        set(7, 10, "Tactician's Cape", "전략가의 망토");
        set(8, 8, "Blue Buff", "푸른 파수꾼");
        set(8, 9, "Adaptive Helm", "적응형 투구");
        set(8, 10, "Prodigy Emblem", "신동 상징");
        set(9, 9, "Dragon's Claw", "용의 발톱");
        set(9, 10, "Slayer Emblem", "학살자 상징");
        set(10, 10, "Tactician's Shield", "전략가의 방패");
    }

    private static void set(int i, int j, String name, String ko){
        KO.put(name, ko);
        COMBOS[i][j] = name;
        COMBOS[j][i] = name;
    }

    // Evergreen damage/utility tags for the opponent tech read (Phase 2). These are
    // item PROPERTIES (Infinity Edge is always AD, Rabadon's always AP), not "what
    // pros run" meta, so upkeep is per-SET (new items / renames) not per-patch.
    private static final java.util.Set<String> AP_ITEMS = new java.util.HashSet<>(java.util.Arrays.asList(
        "Rabadon's Deathcap","Jeweled Gauntlet","Archangel's Staff","Ionic Spark","Blue Buff"));
    private static final java.util.Set<String> AD_ITEMS = new java.util.HashSet<>(java.util.Arrays.asList(
        "Infinity Edge","Deathblade","Giant Slayer","Kraken's Fury","Last Whisper","Guinsoo's Rageblade"));
    private static final java.util.Set<String> HEAL_ITEMS = new java.util.HashSet<>(java.util.Arrays.asList(
        "Bloodthirster","Hand of Justice","Hextech Gunblade"));
    public static boolean isApItem(String item)   { return AP_ITEMS.contains(item); }
    public static boolean isAdItem(String item)   { return AD_ITEMS.contains(item); }
    public static boolean isHealItem(String item) { return HEAL_ITEMS.contains(item); }

    /** Distinct completed-item names from the combine matrix, in first-seen order. */
    public static java.util.List<String> fullItems() {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>();
        for (int i = 1; i < COMBOS.length; i++)
            for (int j = 1; j < COMBOS.length; j++)
                if (COMBOS[i][j] != null && !COMBOS[i][j].isEmpty()) s.add(COMBOS[i][j]);
        return new java.util.ArrayList<>(s);
    }

    private ItemData() {}
}
