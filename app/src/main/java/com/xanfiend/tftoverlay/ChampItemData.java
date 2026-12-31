package com.xanfiend.tftoverlay;

import java.util.HashMap;
import java.util.Map;

/*
 * ============================================================
 *  CHAMPION META BUILDS  --  best-in-slot items per carry
 * ============================================================
 *
 *  Feeds the BUILDS tab (and COACH): tap a champion -> see the items that
 *  are meta on them THIS patch, the comp they carry, and a one-line tip.
 *
 *  ---- SET 19 "PRISMATIC TOUR": NOT LOADED (INTENTIONALLY EMPTY) ----
 *  The Set 18 patch 18.7 snapshot (items / comps / unit tiers) was removed when
 *  the roster moved to Set 19. No verified Set 19 BIS-build / carry-tier source
 *  has been checked in yet, and inventing tiers or best-in-slot items would be
 *  worse than showing nothing — so both tables are empty and hasAny() is false.
 *  The BUILDS tab and COACH show a concise "not loaded yet" notice instead of
 *  stale advice. To refill: add builds with a documented tier-list source,
 *  bump SET_LABEL / PATCH, and keep keys in SetData.CHAMPS (both Akali variants
 *  are "Akali (K/DA)" / "Akali (True Damage)").
 * ============================================================
 */
public final class ChampItemData {

    // Live patch this build data reflects. Shown in the BUILDS tab (empty = not loaded).
    public static final String PATCH = "";
    // Set this data was written for; the BUILDS tab warns when the live set differs.
    public static final String SET_LABEL = "Set 19";

    /** One champion's meta build. */
    public static final class Build {
        public final String role;    // "AD Carry", "AP Carry", "Tank", "Bruiser"
        public final String[] items; // best-in-slot items, best first (usually 3)
        public final String comp;    // headline comp this carry anchors
        public final String note;    // one-line tip, "" if none
        public Build(String role, String[] items, String comp, String note){
            this.role=role; this.items=items; this.comp=comp; this.note=note;
        }
    }

    private static final Map<String,Build> M = new HashMap<>();
    // ---- unit tier list (Set 19: unrated — no verified tier-list source yet) ----
    private static final Map<String,String> TIER = new HashMap<>();

    /** True once at least one verified Set 19 build exists. When false the UI
     *  shows a "builds not loaded" notice and must not claim any carry is meta. */
    public static boolean hasAny(){ return !M.isEmpty(); }

    /** Tier letter ("S"/"A"/"B"/"C") for a champion, or "" if unranked this patch. */
    public static String tierOf(String champ){ String t=TIER.get(champ); return t==null?"":t; }

    /** Verified meta build for a champion, or null if it has no entry this patch. */
    public static Build get(String champ){ return M.get(champ); }

    /** True if the champion is a marked meta carry/itemizer this patch. */
    public static boolean has(String champ){ return M.containsKey(champ); }

    /** Every champion with a build; for roster-consistency tests. */
    static java.util.Set<String> names(){ return M.keySet(); }

    private ChampItemData() {}
}
