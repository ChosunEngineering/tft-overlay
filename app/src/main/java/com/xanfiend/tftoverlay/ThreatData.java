package com.xanfiend.tftoverlay;

import java.util.HashMap;
import java.util.Map;

/*
 * ============================================================
 *  POSITIONING ROLES  --  where each unit wants to stand
 * ============================================================
 *
 *  Feeds the POSITION sub-tab. Unlike item metas, a champion's
 *  positioning role barely moves patch-to-patch (a backline
 *  hypercarry stays backline; a tank stays front), so this list
 *  is far more durable than ChampItemData and does NOT need a
 *  per-patch refresh — only a per-SET refresh when the roster
 *  changes.
 *
 *  role:
 *    FRONT — tanks / bruisers: front two rows, soak damage.
 *    BACK  — ranged / AP carries: back corner, max distance.
 *    FLANK — assassins / divers / blink units: side or front
 *            corner so they reach the enemy backline fast.
 *
 *  Only units with a clear role are listed; everything else
 *  falls back to a guess from ChampItemData's role string, then
 *  to BACK (the safe default — better to over-protect a unit
 *  than to feed it to the front).
 *
 *  ---- SET 19 "PRISMATIC TOUR": ROLES NOT LOADED (INTENTIONALLY EMPTY) ----
 *  The Set 18 role map / AoE / AP-AD hints were removed with the Set 19
 *  roster switch. CDragon publish role/range labels, but mapping those to
 *  front/back/flank + AoE/AP-AD tags is editorial and no verified Set 19
 *  table has been checked in. Everything is empty and hasVerifiedRoles() is
 *  false: PositionAdvisor does NOT pretend every unit is backline — it sets
 *  rolesKnown=false, skips the placement map and shows the evergreen
 *  fundamentals plus a concise "roles not loaded" notice.
 * ============================================================
 */
public final class ThreatData {

    public static final String FRONT = "FRONT";
    public static final String BACK  = "BACK";
    public static final String FLANK = "FLANK";

    private static final Map<String,String> ROLE = new HashMap<>();

    // ---- threat archetypes (orthogonal to role) — drive counter-positioning ----
    private static final java.util.Set<String> HOOK = new java.util.HashSet<>();
    private static final java.util.Set<String> AOE  = new java.util.HashSet<>();

    // ---- damage type of the carries — drives defensive itemization (MR vs Armor) ----
    private static final java.util.Set<String> AP = new java.util.HashSet<>();
    private static final java.util.Set<String> AD = new java.util.HashSet<>();

    /** True once verified Set 19 positioning roles exist. When false the
     *  POSITION tab omits the placement map instead of guessing. */
    public static boolean hasVerifiedRoles(){ return !ROLE.isEmpty(); }

    public static boolean isHook(String champ){ return HOOK.contains(champ); }
    public static boolean isAoe(String champ){ return AOE.contains(champ); }

    /** "AP", "AD", or "" if the champ isn't a classified damage carry. */
    public static String damageType(String champ){
        if(AP.contains(champ)) return "AP";
        if(AD.contains(champ)) return "AD";
        return "";
    }

    /** Positioning role for a champion. Falls back to ChampItemData's role
     *  string, then to BACK if nothing is known. Never returns null. */
    public static String roleOf(String champ){
        String role = ROLE.get(champ);
        if(role != null) return role;
        ChampItemData.Build b = ChampItemData.get(champ);
        if(b != null){
            String r = b.role == null ? "" : b.role.toLowerCase();
            if(r.contains("tank") || r.contains("bruiser") || r.contains("front")) return FRONT;
            if(r.contains("assassin") || r.contains("dive") || r.contains("flank")) return FLANK;
            return BACK; // any "carry" role defaults to backline
        }
        return BACK;
    }

    /** Every champion named in any table here; for roster-consistency tests. */
    static java.util.Set<String> names(){
        java.util.Set<String> all = new java.util.HashSet<>(ROLE.keySet());
        all.addAll(HOOK); all.addAll(AOE); all.addAll(AP); all.addAll(AD);
        return all;
    }

    private ThreatData(){}
}
