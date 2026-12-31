package com.xanfiend.tftoverlay;

/*
 * Early-game opener reference for the OPENER sub-tab. Deliberately EVERGREEN —
 * stage-by-stage tempo/econ fundamentals and item-slam priorities that hold
 * across patches and sets, so this needs no per-patch upkeep (unlike the
 * ChampItemData build metas). Pure static data, no Android.
 */
public final class OpenerData {

    // {heading, body} — the standard arc of a game by stage.
    public static final String[][] PHASES = {
        {"Stage 1  ·  econ & components",
            "Take components and the strongest unit on every carousel — favour a component for your likely carry. Don't roll. Hold any pairs. Let interest build."},
        {"Stage 2  ·  strongest board + one streak",
            "Play your strongest board each round. Pick ONE streak and commit — win-streak for tempo gold or lose-streak to save — never flip-flop, that loses both bonuses. Slam 1-2 strong tempo items if you're bleeding HP."},
        {"Stage 3  ·  stabilize or bank",
            "Aim for 50 gold (max interest) if HP allows. Level to 6 by 3-2. If you're low (under ~40 HP), roll a little at 3-2 to stabilize. Start committing to your final comp."},
        {"Stage 4  ·  main roll-down",
            "The big one. Level 7 at 4-1 (or 8 at 4-5 for a higher-cost comp) and roll for your 2-stars. Slam your carry's items now — this is the fight that decides your game."},
        {"Stage 5+  ·  finish the board",
            "Level 8-9, hunt upgrades and 5-costs. Stabilize a strong board first, then push levels only while healthy. 3-stars only if you're already winning."},
    };

    // {carry type, what to hold / slam} — tempo item priority.
    public static final String[][] SLAMS = {
        {"AD carry",       "Hold B.F. Sword — Deathblade / Infinity Edge / Giant Slayer are safe slams."},
        {"AP carry",       "Hold Rod — Hextech Gunblade / Jeweled Gauntlet / Archangel's."},
        {"Attack speed",   "Hold Bow — Guinsoo's / Last Whisper / Kraken's Fury."},
        {"Mana carry",     "Hold Tear — Spear of Shojin / Blue Buff / Archangel's."},
        {"Tank",           "Hold Belt + Vest — Warmog's, Bramble, Sunfire, Gargoyle are always useful."},
        {"Always good",    "Morellonomicon, Hand of Justice, Sunfire — slam freely to hold tempo."},
    };

    // One-line evergreen principles.
    public static final String[] PRINCIPLES = {
        "Slam tempo items — losing a streak costs more than a slightly-wrong item.",
        "Commit to ONE streak (win or loss); flip-flopping loses both bonuses.",
        "Don't roll on econ unless stabilizing low HP — interest compounds.",
        "Scout the lobby every round — check who you are about to fight and position to beat their board.",
    };

    // Korean, same order as above
    static final String[][] PHASES_KO = {
        {"1스테이지: 재료 모으기", "재료와 가장 강한 챔피언을 고르세요. 리롤하지 말고, 같은 챔피언 두 장은 팔지 마세요."},
        {"2스테이지: 강한 보드, 연승이나 연패", "매 라운드 가장 강한 보드로 싸우세요. 연승이나 연패 중 하나만 정해서 이어 가세요. 체력이 많이 깎이면 아이템 한두 개를 먼저 완성하세요."},
        {"3스테이지: 모으거나 버티기", "체력이 괜찮으면 50골드까지 모으세요. 3-2에 6레벨이 기준이에요. 체력이 40 아래면 3-2에 조금 리롤해서 버티세요."},
        {"4스테이지: 크게 리롤하는 때", "4-1에 7레벨, 비싼 챔피언을 노리면 4-5에 8레벨이 기준이에요. 이때 리롤해서 2성을 맞추고 주력 아이템을 완성하세요."},
        {"5스테이지부터: 마무리", "8~9레벨에서 5코스트와 업그레이드를 노리세요. 먼저 보드를 안정시키고, 체력이 넉넉할 때 레벨을 올리세요."},
    };
    static final String[][] SLAMS_KO = {
        {"공격력 주력", "대검을 챙기세요. 죽음의 검, 무한의 대검, 거인 학살자가 무난해요."},
        {"주문력 주력", "지팡이를 챙기세요. 마법공학 총검, 보석 건틀릿, 대천사의 지팡이가 무난해요."},
        {"공격 속도", "곡궁을 챙기세요. 구인수의 격노검, 최후의 속삭임, 크라켄의 분노가 있어요."},
        {"스킬을 자주 쓰는 주력", "눈물을 챙기세요. 쇼진의 창, 푸른 파수꾼, 대천사의 지팡이가 있어요."},
        {"탱커", "허리띠와 조끼를 챙기세요. 워모그의 갑옷, 덤불 조끼, 태양불꽃 망토, 가고일 돌갑옷이 쓸모 있어요."},
        {"언제나 무난", "모렐로노미콘, 정의의 손길, 태양불꽃 망토는 부담 없이 완성해도 돼요."},
    };
    static final String[] PRINCIPLES_KO = {
        "아이템은 아끼지 말고 완성하세요. 연승이 끊기는 손해가 더 커요.",
        "연승이나 연패 중 하나만 이어 가세요. 오락가락하면 둘 다 보너스가 없어요.",
        "체력이 낮을 때가 아니면 초반에 리롤하지 마세요. 이자가 쌓여요.",
        "라운드마다 다음 상대의 보드를 보고 배치를 바꾸세요.",
    };
    // Positioning basics that hold in every set.
    static final String[][] POSITIONS = {
        {"Keep your main damage dealer at the back", "Put them in a back corner, as far from melee enemies as possible."},
        {"Move that corner around", "Look at your next opponent first. If you never move, they can aim at the same spot every fight."},
        {"Give them a bodyguard", "Stand a tanky champion beside the corner so attackers reach that one first."},
        {"Spread out or stay close", "Leave one hex between champions against area damage. Bunch up only when they have none."},
    };
    static final String[][] POSITIONS_KO = {
        {"주력은 맨 뒷줄 구석에", "가까이서 싸우는 적과 가장 먼 자리예요."},
        {"구석을 가끔 바꾸기", "다음 상대를 먼저 보고 정하세요. 늘 같은 자리면 상대가 그곳을 노려요."},
        {"옆에 단단한 챔피언 두기", "파고드는 적이 주력보다 단단한 챔피언을 먼저 치게 돼요."},
        {"흩어질지 모일지 정하기", "상대가 넓게 때리면 한 칸씩 띄우세요. 상대에게 넓은 공격이 없을 때만 모으세요."},
    };
    static String[][] positions(){ return Loc.ko() ? POSITIONS_KO : POSITIONS; }
    static String[][] phases(){ return Loc.ko() ? PHASES_KO : PHASES; }
    static String[][] slams(){ return Loc.ko() ? SLAMS_KO : SLAMS; }
    static String[] principles(){ return Loc.ko() ? PRINCIPLES_KO : PRINCIPLES; }

    private OpenerData(){}
}
