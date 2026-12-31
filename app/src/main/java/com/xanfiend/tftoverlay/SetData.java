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
 *  The per-set fields (SET_NAME, PATCH, SIZE, CHAMPS, GODS, KO_CHAMPS,
 *  UNLOCKABLE) are non-final: RemoteData overwrites them at startup from the
 *  cached remote JSON. Treat them as read-only everywhere else.
 *
 *  CHAMPS layout: index = cost. Index 0 is empty on purpose so
 *  CHAMPS[1] is 1-cost, CHAMPS[2] is 2-cost, etc.
 *  Set 19 "Prismatic Tour" adds a 7-cost tier: index 6 stays empty (no 6-cost)
 *  and CHAMPS[7] holds the four 7-cost unlockables (bag size 9 each). The
 *  8-row layout is the same shape RemoteData / gen_setdata.py validate.
 *  Strip spaces and apostrophes from names (e.g. "Bel'Veth" -> "Belveth",
 *  "Twisted Fate" -> "TwistedFate"). Keep them readable but joined.
 *  Set 19 has TWO distinct "Akali" units, so they carry a unique key built
 *  from their trait: "Akali (K/DA)" and "Akali (True Damage)".
 * ============================================================
 */
public final class SetData {

    // Display name of the current set
    public static String SET_NAME = "Set 19 - Prismatic Tour";

    // Patch the bundled/synced data corresponds to (for the staleness banner).
    public static String PATCH = "19.2";

    // Pool sizes by cost: [unused, 1-cost, 2-cost, 3-cost, 4-cost, 5-cost, (6-cost), (7-cost)]
    // Set 19 bag sizes (copies of EACH champion): 30 / 25 / 18 / 10 / 9 and 9 for the
    // four 7-cost units (Riot 19.1 notes: "units above 5 gold ... have the same unit
    // pool sizes (9 for Legendary units)"). No 6-cost tier exists -> SIZE[6] = 0.
    public static int[] SIZE = {0, 30, 25, 18, 10, 9, 0, 9};

    // Shop odds per level: row = player level (0-10), columns = 1c..5c, percent.
    // Set 19 table (MetaTFT patch 19.2; TFTFlow / Noxu agree) — identical to the
    // Set 18 values at levels 1-10. 7-cost units are NOT rolled by these odds;
    // they only enter the shop through the unlockable mechanic (next roll's
    // rightmost slot).
    public static final int[][] ODDS = {
        {0,0,0,0,0},{100,0,0,0,0},{100,0,0,0,0},{75,25,0,0,0},
        {55,30,15,0,0},{45,33,20,2,0},{30,40,25,5,0},{16,30,43,10,1},
        {15,20,32,30,3},{10,17,25,33,15},{5,10,20,40,25}
    };

    // XP needed to advance FROM each level (index = current level).
    // Buying XP is always 4 gold for 4 XP; passive +2 XP per round.
    // Set 19 (Riot 19.1 notes: 7->8 = 56 -> 60; MetaTFT / TFTAcademy / TFTFlow
    // agree): 1->2:2, 2->3:2, 3->4:6, 4->5:10, 5->6:20, 6->7:36, 7->8:60,
    // 8->9:68, 9->10:68.
    public static final int[] XP_TO_NEXT = {0, 2, 2, 6, 10, 20, 36, 60, 68, 68, 0};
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
    public static boolean[][] EVENT_UNLOCKABLE = null;
    public static String[] EVENT_GODS = null;

    private static String stdName; private static int[] stdSize;
    private static String[][] stdChamps; private static String[] stdGods;
    private static String[][] stdKoChamps; private static boolean[][] stdUnlockable;
    private static boolean eventActive = false;

    public static synchronized boolean eventAvailable(){ return EVENT_CHAMPS != null; }
    public static synchronized boolean isEventActive(){ return eventActive; }

    /** Swap the active roster; returns true when the requested state is in effect. */
    public static synchronized boolean applyEventRoster(boolean on){
        if(on == eventActive) return true;
        if(on){
            if(EVENT_CHAMPS == null) return false;
            stdName=SET_NAME; stdSize=SIZE; stdChamps=CHAMPS; stdGods=GODS;
            stdKoChamps=KO_CHAMPS; stdUnlockable=UNLOCKABLE;
            if(EVENT_NAME != null) SET_NAME = EVENT_NAME;
            if(EVENT_SIZE != null) SIZE = EVENT_SIZE;
            CHAMPS = EVENT_CHAMPS;
            KO_CHAMPS = EVENT_KO_CHAMPS;
            UNLOCKABLE = EVENT_UNLOCKABLE;
            GODS = EVENT_GODS != null ? EVENT_GODS : new String[0];
            eventActive = true;
        } else {
            if(stdChamps != null){
                SET_NAME=stdName; SIZE=stdSize; CHAMPS=stdChamps; GODS=stdGods;
                KO_CHAMPS=stdKoChamps; UNLOCKABLE=stdUnlockable;
            }
            eventActive = false;
        }
        // every roster-derived cache must rebuild against the new list
        Pool.invalidateData();
        ScreenScanner.invalidateRosterCaches();
        ChampionTemplates.reset();   // learned sprites re-resolve against the new roster on next load
        return true;
    }

    // Champions grouped by cost. Index 0 stays empty; Set 19 adds index 7 (7-cost)
    // with index 6 left empty because there is no 6-cost tier.
    // Source: CommunityDragon latest en_us.json sets["19"].champions (94 entries,
    // 2026-12-31), with the four 7-cost units lifted out of CDragon's cost-5 row
    // (Riot 19.1 notes / MetaTFT / TFTAcademy: Baron Nashor, Rakan, Smeech, Sona)
    // and the two Akali variants kept apart by apiName.
    public static String[][] CHAMPS = {
        {}, // index 0 unused

        // 1-cost (15)
        {"Elise","Gnar","Katarina","Kayn","Kennen","Kobuko","Lillia","Neeko","Olaf","Sett","Taric","Varus","Yunara","Ziggs","Zoe"},

        // 2-cost (18)
        {"Annie","Ashe","Camille","Ezreal","Gragas","Illaoi","Jax","Karthus","Lucian","Lulu","Lux","Nasus","Qiyana","RenataGlasc","Renekton","Samira","Seraphine","Tristana"},

        // 3-cost (16)
        {"Amumu","Bard","Braum","Briar","Draven","Ekko","Evelynn","Galio","KSante","KaiSa","Malzahar","Senna","Swain","Syndra","Tibbers","Viego"},

        // 4-cost (22)
        {"Ahri","Alistar","Alune","Aurora","Garen","Graves","Jhin","Jinx","Kayle","Leona","Locke","Mel","Shyvana","Thresh","Vayne","Wukong","Xayah","Yasuo","Yone","Yorick","Yuumi","Zac"},

        // 5-cost (19)
        {"Akali (K/DA)","Akali (True Damage)","Aphelios","DrMundo","Gwen","Janna","LeeSin","MissFortune","Mordekaiser","Nidalee","NunuWillump","Pyke","Rell","Taliyah","Teemo","TwistedFate","Vi","Vladimir","Zeri"},

        {}, // index 6: no 6-cost tier in Set 19

        // 7-cost (4) — unlock-only, bag size 9
        {"BaronNashor","Rakan","Smeech","Sona"}
    };

    // Korean champion names, index-for-index parallel to CHAMPS above. Bundled
    // fallback comes from CommunityDragon ko_kr.json Set 19, matched to the
    // English table through the locale-stable apiName. RemoteData overwrites it
    // when the synced JSON carries a valid "koChamps" table. Null when no Korean
    // table is available; the scanner then simply matches English names only.
    // NOTE: CDragon's Korean name for BOTH Akali variants is "아칼리" — the shared
    // alias matches either variant, and ScreenScanner's popup trait sweep then
    // disambiguates via SetData.resolveVariantByTraits().
    public static String[][] KO_CHAMPS = {
        {}, // index 0 unused

        // 1-cost (15)
        {"엘리스","나르","카타리나","케인","케넨","코부코","릴리아","니코","올라프","세트","타릭","바루스","유나라","직스","조이"},

        // 2-cost (18)
        {"애니","애쉬","카밀","이즈리얼","그라가스","일라오이","잭스","카서스","루시안","룰루","럭스","나서스","키아나","레나타글라스크","레넥톤","사미라","세라핀","트리스타나"},

        // 3-cost (16)
        {"아무무","바드","브라움","브라이어","드레이븐","에코","이블린","갈리오","크산테","카이사","말자하","세나","스웨인","신드라","티버","비에고"},

        // 4-cost (22)
        {"아리","알리스타","알룬","오로라","가렌","그레이브즈","진","징크스","케일","레오나","로크","멜","쉬바나","쓰레쉬","베인","오공","자야","야스오","요네","요릭","유미","자크"},

        // 5-cost (19)
        {"아칼리","아칼리","아펠리오스","문도박사","그웬","잔나","리신","미스포츈","모데카이저","니달리","누누와윌럼프","파이크","렐","탈리야","티모","트위스티드페이트","바이","블라디미르","제리"},

        {}, // index 6: no 6-cost tier in Set 19

        // 7-cost (4)
        {"내셔남작","라칸","스미치","소나"}
    };

    // Unlockable flags, index-for-index parallel to CHAMPS (true = locked behind a
    // quest at game start; joins the shared pool only for players who unlock it).
    // Verified 32-champion Set 19 list (MetaTFT.cc live checklist + Mobalytics /
    // Blitz / SenseOS / TFTSense guides; Riot's set overview confirms 94 units
    // with 32 locked). CDragon carries no unlockable flag, so the list is pinned
    // in scripts/gen_setdata.py by apiName and emitted into setdata.json.
    // Counts by cost: 1-cost 1 / 2-cost 5 / 3-cost 2 / 4-cost 9 / 5-cost 11 / 7-cost 4.
    // Pool/RollMath do NOT simulate unlock-state odds modifiers yet: Pool.remaining
    // uses the full bag size for every champion, which is the post-unlock pool
    // (pre-unlock the unit is simply absent from your shop). This table only marks
    // which units are unlockable so the UI can label them.
    public static boolean[][] UNLOCKABLE = {
        {}, // index 0 unused

        // 1-cost (1): Kobuko
        {false,false,false,false,false,true,false,false,false,false,false,false,false,false,false},

        // 2-cost (5): Ashe, Lulu, Samira, Seraphine, Tristana
        {false,true,false,false,false,false,false,false,false,true,false,false,false,false,false,true,true,true},

        // 3-cost (2): Evelynn, Tibbers
        {false,false,false,false,false,false,true,false,false,false,false,false,false,false,true,false},

        // 4-cost (9): Alistar, Alune, Jinx, Kayle, Thresh, Vayne, Wukong, Yasuo, Zac
        {false,true,true,false,false,false,false,true,true,false,false,false,false,true,true,true,false,true,false,false,false,true},

        // 5-cost (11): Akali (K/DA), Akali (True Damage), Aphelios, Gwen, Janna, LeeSin, Mordekaiser, Pyke, Taliyah, Teemo, Vladimir
        {true,true,true,false,true,true,true,false,true,false,false,true,false,true,true,false,false,true,false},

        {}, // index 6: no 6-cost tier in Set 19

        // 7-cost (4): all four
        {true,true,true,true}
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

    /** Base display name of a disambiguated roster key: "Akali (K/DA)" -> "Akali".
     *  Returns the full name when it carries no " (...)" variant tag. */
    public static String variantBase(String name){
        if(name == null) return "";
        int i = name.indexOf(" (");
        return i > 0 ? name.substring(0, i) : name;
    }

    /** The trait tag that disambiguates a roster variant: "Akali (K/DA)" -> "K/DA",
     *  "Akali (True Damage)" -> "True Damage". Empty when the name is not a variant. */
    public static String variantLabel(String name){
        if(name == null) return "";
        int i = name.indexOf(" (");
        int j = name.lastIndexOf(')');
        return (i > 0 && j > i) ? name.substring(i + 2, j) : "";
    }

    /** Resolve a same-name roster variant from the traits read in its unit popup.
     *  Returns the variant whose parenthesised tag appears in `traits` when exactly
     *  one matches (e.g. Akali (K/DA) + "True Damage" -> Akali (True Damage));
     *  otherwise returns the input unchanged. */
    public static String resolveVariantByTraits(String unit, java.util.List<String> traits){
        if(unit == null || traits == null || traits.isEmpty()) return unit;
        if(variantLabel(unit).isEmpty()) return unit;
        String base = variantBase(unit);
        String hit = null;
        String[][] champs = CHAMPS;
        if(champs != null){
            for(int t = 0; t < champs.length && hit == null; t++){
                String[] row = champs[t];
                if(row == null) continue;
                for(int i = 0; i < row.length; i++){
                    String n = row[i];
                    if(n == null) continue;
                    String label = variantLabel(n);
                    if(!label.isEmpty() && variantBase(n).equals(base) && traits.contains(label)){ hit = n; break; }
                }
            }
        }
        return hit != null ? hit : unit;
    }

    // KO_CHAMPS is written without spaces so screen reading can match it; these are
    // the ones that read wrong that way.
    private static String spaced(String ko){
        if(ko == null) return null;
        switch(ko){
            case "레나타글라스크":   return "레나타 글라스크";
            case "문도박사":         return "문도 박사";
            case "리신":             return "리 신";
            case "미스포츈":         return "미스 포츈";
            case "누누와윌럼프":     return "누누와 윌럼프";
            case "트위스티드페이트": return "트위스티드 페이트";
            default:                 return ko;
        }
    }
    /** The name the player sees: the Korean one on a Korean phone, the roster key
     *  otherwise. Two variants that share a Korean name keep their trait beside it. */
    public static String label(String name){
        if(!Loc.ko() || KO_CHAMPS == null) return name;
        for(int c=1;c<CHAMPS.length && c<KO_CHAMPS.length;c++){
            for(int i=0;i<CHAMPS[c].length && i<KO_CHAMPS[c].length;i++){
                if(!CHAMPS[c][i].equals(name)) continue;
                String ko = spaced(KO_CHAMPS[c][i]);
                if(ko == null || ko.isEmpty()) return name;
                String v = variantLabel(name);
                if(v.isEmpty()) return ko;
                String kv = TraitData.koName(v);
                return ko+" "+(kv == null ? v : kv);
            }
        }
        return name;
    }

    /** True when the roster entry is one of the Set 19 unlockable champions. */
    public static boolean isUnlockable(String name){
        if(name == null) return false;
        boolean[][] u = UNLOCKABLE;
        String[][] champs = CHAMPS;
        if(u == null || champs == null || u.length != champs.length) return false;
        for(int t = 1; t < champs.length; t++){
            String[] row = champs[t];
            if(row == null || u[t] == null || u[t].length != row.length) continue;
            for(int i = 0; i < row.length; i++)
                if(name.equals(row[i])) return u[t][i];
        }
        return false;
    }

    /** Canonical (English) champion key for an English name or its Korean alias
     *  ("아칼리" / "Akali" -> "Akali (K/DA)", "렉'사이" -> "RekSai"), or null when
     *  the name is not in the active roster. Pool/item/trait tables are keyed by
     *  the English name, so Korean OCR results resolve through this.
     *  Same-name variants ("Akali (K/DA)" / "Akali (True Damage)") resolve by
     *  their full key; the bare base alias returns the first variant and the
     *  popup scanner corrects it with trait context (resolveVariantByTraits). */
    public static String canonicalChamp(String name){
        String key = champKey(name);
        if(key.isEmpty()) return null;
        String[][] champs = CHAMPS;
        if(champs == null) return null;
        // 1) exact roster key ("Akali (K/DA)" -> itself)
        for(int t = 0; t < champs.length; t++){
            String[] row = champs[t];
            if(row == null) continue;
            for(int i = 0; i < row.length; i++)
                if(row[i] != null && champKey(row[i]).equals(key)) return row[i];
        }
        // 2) base alias of a variant ("Akali" -> first variant sharing that base)
        for(int t = 0; t < champs.length; t++){
            String[] row = champs[t];
            if(row == null) continue;
            for(int i = 0; i < row.length; i++){
                String n = row[i];
                if(n == null) continue;
                if(!variantLabel(n).isEmpty() && champKey(variantBase(n)).equals(key)) return n;
            }
        }
        // 3) Korean alias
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
