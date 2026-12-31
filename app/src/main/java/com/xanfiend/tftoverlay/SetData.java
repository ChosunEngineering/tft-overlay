package com.xanfiend.tftoverlay;

/*
 * ============================================================
 *  TFT SET DATA  --  THIS IS THE ONLY FILE TO EDIT EACH SET
 * ============================================================
 *
 *  When a new set drops:
 *    1. Change SET_NAME to the new set.
 *    2. Replace the champion names in CHAMPS (grouped by cost).
 *    3. Only touch SIZE if Riot changes pool sizes (rare).
 *    4. Save, push. The build makes a fresh APK automatically.
 *
 *  Do NOT edit Pool.java, OverlayService.java, or anything else
 *  for a normal set update -- everything reads from here.
 *
 *  When a new set drops you no longer need to ship an APK: edit
 *  data/setdata.json in the repo and the app pulls it on next launch
 *  (see RemoteData). The values below are the BUNDLED FALLBACK used
 *  offline / before the first successful sync, so keep them current too.
 *
 *  The per-set fields (SET_NAME, PATCH, SIZE, CHAMPS, GODS) are non-final:
 *  RemoteData overwrites them at startup from the cached remote JSON. Treat
 *  them as read-only everywhere else.
 *
 *  CHAMPS layout: index = cost. Index 0 is empty on purpose so
 *  CHAMPS[1] is 1-cost, CHAMPS[2] is 2-cost, etc.
 *  Strip spaces and apostrophes from names (e.g. "Bel'Veth" -> "Belveth",
 *  "Twisted Fate" -> "TwistedFate"). Keep them readable but joined.
 * ============================================================
 */
public final class SetData {

    // Display name of the current set
    public static String SET_NAME = "Set 18 - Enchanted Wilds";

    // Patch the bundled/synced data corresponds to (for the staleness banner).
    public static String PATCH = "";

    // Pool sizes by cost: [unused, 1-cost, 2-cost, 3-cost, 4-cost, 5-cost, (6-cost), (7-cost)]
    // Set 18 bag sizes (copies of EACH champion): 30 / 25 / 18 / 10 / 9.
    // If a set adds a 7-cost tier (e.g. Set 19), extend to 8 elements: {..., 0, N}.
    public static int[] SIZE = {0, 30, 25, 18, 10, 9};

    // Shop odds per level: row = player level (0-10), columns = 1c..5c, percent.
    // Set 18 table (MetaTFT, TFTFlow, Redeemer, Noxu and TFTCodex agree). A couple of
    // sites list level 7 as 19/30/40/10/1; the majority figure is used here.
    public static final int[][] ODDS = {
        {0,0,0,0,0},{100,0,0,0,0},{100,0,0,0,0},{75,25,0,0,0},
        {55,30,15,0,0},{45,33,20,2,0},{30,40,25,5,0},{16,30,43,10,1},
        {15,20,32,30,3},{10,17,25,33,15},{5,10,20,40,25}
    };

    // XP needed to advance FROM each level (index = current level).
    // Buying XP is always 4 gold for 4 XP; passive +2 XP per round.
    // Standard recent-set values — verify per set.
    public static final int[] XP_TO_NEXT = {0, 2, 2, 6, 10, 20, 36, 48, 80, 84, 0};
    public static final int PASSIVE_XP_PER_ROUND = 2;

    // Base player damage on a round loss, by stage (index = stage, stage 7+ uses
    // the last entry). Total damage = base + 1 per surviving enemy unit.
    public static final int[] STAGE_BASE_DMG = {0, 0, 2, 5, 8, 10, 12, 17};

    // Realm of Gods picks (a Set 17 mechanic). Empty when the live set has no
    // gods; the GOLD tab hides the tracker then. Remote data can refill it.
    public static String[] GODS = {};

    // ---- EVENT MODE roster (optional, from remote setdata.json "event") ----
    // A live event queue can run a COMPLETELY different champion pool alongside
    // the standard set. RemoteData fills these when the payload carries an
    // "event" object; null means no event data. The GAME MODE switch swaps the
    // ACTIVE roster via applyEventRoster — standard fields are backed up on the
    // first swap and restored when switching back.
    public static String EVENT_NAME = null;
    public static int[] EVENT_SIZE = null;
    public static String[][] EVENT_CHAMPS = null;
    public static String[][] EVENT_KO_CHAMPS = null;
    public static String[] EVENT_GODS = null;

    private static String stdName; private static int[] stdSize;
    private static String[][] stdChamps; private static String[] stdGods;
    private static String[][] stdKoChamps;
    private static boolean eventActive = false;

    public static synchronized boolean eventAvailable(){ return EVENT_CHAMPS != null; }
    public static synchronized boolean isEventActive(){ return eventActive; }

    /** Swap the active roster; returns true when the requested state is in effect. */
    public static synchronized boolean applyEventRoster(boolean on){
        if(on == eventActive) return true;
        if(on){
            if(EVENT_CHAMPS == null) return false;
            stdName=SET_NAME; stdSize=SIZE; stdChamps=CHAMPS; stdGods=GODS; stdKoChamps=KO_CHAMPS;
            if(EVENT_NAME != null) SET_NAME = EVENT_NAME;
            if(EVENT_SIZE != null) SIZE = EVENT_SIZE;
            CHAMPS = EVENT_CHAMPS;
            KO_CHAMPS = EVENT_KO_CHAMPS;
            GODS = EVENT_GODS != null ? EVENT_GODS : new String[0];
            eventActive = true;
        } else {
            if(stdChamps != null){ SET_NAME=stdName; SIZE=stdSize; CHAMPS=stdChamps; GODS=stdGods; KO_CHAMPS=stdKoChamps; }
            eventActive = false;
        }
        // every roster-derived cache must rebuild against the new list
        Pool.invalidateData();
        ScreenScanner.invalidateRosterCaches();
        ChampionTemplates.reset();   // learned sprites re-resolve against the new roster on next load
        return true;
    }

    // Champions grouped by cost. Index 0 stays empty.
    public static String[][] CHAMPS = {
        {}, // index 0 unused

        // 1-cost
        {"Akali","Camille","Cinderling","Karma","Kobuko","Leona","Ornn",
         "Pebbles","Rakan","RekSai","Varus","Veigar","Xayah","Yorick"},

        // 2-cost
        {"Alistar","Caitlyn","Elise","Gromp","Kayle","Leblanc","Murkwolf",
         "Scuttlecrab","Sejuani","Shen","Teemo","Warwick","Yunara"},

        // 3-cost
        {"Azir","Cassiopeia","Diana","Fiddlesticks","Hecarim","Khazix","Kogmaw",
         "Krug","MamaBeak","MasterYi","Rammus","Rengar","Tristana","Vi"},

        // 4-cost
        {"Ahri","Amumu","Aphelios","Brambleback","Ezreal","Lillia","Malphite",
         "Morgana","Nidalee","Sentinel","Sett","Sivir","Soraka","Zyra"},

        // 5-cost
        {"Alune","Ashe","Draven","ElderDragon","Gnar","Ivern","Kennen",
         "Lux","Maokai","Taric"}
    };

    // Korean champion names, index-for-index parallel to CHAMPS above. Bundled
    // fallback comes from CommunityDragon ko_kr.json Set 18, matched to the
    // English table through the locale-stable apiName (DA_18_Akali_AD -> 아칼리,
    // DA_18_RekSai -> 렉사이); RemoteData overwrites it when the synced JSON
    // carries a valid "koChamps" table. Null when no Korean table is available;
    // the scanner then simply matches English names only.
    public static String[][] KO_CHAMPS = {
        {}, // index 0 unused

        // 1-cost
        {"아칼리","카밀","불타는묘목","카르마","코부코","레오나","오른",
         "조약돌","라칸","렉사이","바루스","베이가","자야","요릭"},

        // 2-cost
        {"알리스타","케이틀린","엘리스","심술두꺼비","케일","르블랑","어스름늑대",
         "바위게","세주아니","쉔","티모","워윅","유나라"},

        // 3-cost
        {"아지르","카시오페아","다이애나","피들스틱","헤카림","카직스","코그모",
         "돌거북","어미부리","마스터이","람머스","렝가","트리스타나","바이"},

        // 4-cost
        {"아리","아무무","아펠리오스","덩굴정령","이즈리얼","릴리아","말파이트",
         "모르가나","니달리","감시자","세트","시비르","소라카","자이라"},

        // 5-cost
        {"알룬","애쉬","드레이븐","장로드래곤","나르","아이번","케넨",
         "럭스","마오카이","타릭"}
    };

    /** Lowercase a-z, 0-9 and Hangul syllables — same key rule as the scanner. */
    private static String champKey(String s){
        if(s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for(int i = 0; i < s.length(); i++){
            char c = s.charAt(i);
            if(c >= 'A' && c <= 'Z') c += 32;
            if((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || (c >= '\uAC00' && c <= '\uD7A3')) b.append(c);
        }
        return b.toString();
    }

    /** Canonical (English) champion key for an English name or its Korean alias
     *  ("아칼리" / "Akali" -> "Akali", "렉'사이" -> "RekSai"), or null when the
     *  name is not in the active roster. Pool/item/trait tables are keyed by the
     *  English name, so Korean OCR results resolve through this. */
    public static String canonicalChamp(String name){
        String key = champKey(name);
        if(key.isEmpty()) return null;
        String[][] champs = CHAMPS;
        if(champs == null) return null;
        for(int t = 0; t < champs.length; t++){
            String[] row = champs[t];
            if(row == null) continue;
            for(int i = 0; i < row.length; i++)
                if(row[i] != null && champKey(row[i]).equals(key)) return row[i];
        }
        String[][] ko = KO_CHAMPS;
        if(ko != null){
            for(int t = 0; t < champs.length && t < ko.length; t++){
                String[] crow = champs[t], krow = ko[t];
                if(crow == null || krow == null) continue;
                for(int i = 0; i < crow.length && i < krow.length; i++)
                    if(crow[i] != null && krow[i] != null && champKey(krow[i]).equals(key)) return crow[i];
            }
        }
        return null;
    }

    private SetData() {} // no instances
}
