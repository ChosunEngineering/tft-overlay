package com.xanfiend.tftoverlay;

/*
 * ============================================================
 *  AUGMENT REFERENCE  --  UPDATE THIS FILE EACH SET / PATCH
 * ============================================================
 *
 *  Augments and the meta change every patch and are fully
 *  replaced every set. When a new set/patch lands:
 *    1. Update COMP_PRIORITIES with the current meta comps and
 *       what augment TYPES each wants (from a tier list you trust).
 *    2. Update EXCLUSIONS with any "pick X, lose Y" rules
 *       (Riot patch notes are the source of truth for these).
 *    3. MECHANICS rarely changes (armory timing, free rerolls).
 *
 *  ---- SET 19 "PRISMATIC TOUR": NOT RATED YET (INTENTIONALLY EMPTY) ----
 *  The Set 18 patch 18.7 tier list (S/A/B/C placements, comp tags, comp
 *  priorities, exclusions) was removed when the roster moved to Set 19.
 *  CommunityDragon confirms 353 Set 19 augments with names, Korean names and
 *  rarity (Silver/Gold/Prismatic), but it carries NO combat-power S/A/B/C
 *  tier, NO comp pairing and NO exclusion rules — those are editorial and no
 *  verified Set 19 tier list has been checked in. Rather than fabricate them,
 *  every editorial table is empty and hasTiers() is false: the AUGMENTS tab
 *  shows a concise "not rated yet" notice and the scanner simply matches no
 *  augment names until verified ratings are added.
 * ============================================================
 */
public final class AugmentData {

    public static final String SET_LABEL = "Set 19";
    // Patch this data reflects; empty = not loaded.
    public static final String PATCH = "";

    // ---- Per-augment tier list ----
    // Each entry: display name, tier (S/A/B/C), comma-separated comp tags ("" = universal).
    // Update every patch. Tiers are editorial; verify against current tier lists.
    public static final class AugmentEntry {
        public final String name;
        public final String tier;
        public final String comps;
        // Korean client name from CommunityDragon ko_kr.json (matched by apiName),
        // or null when no verified entry exists. Used only to resolve Korean OCR
        // text back to `name`.
        public final String ko;
        public AugmentEntry(String name, String tier, String comps) {
            this(name, tier, comps, null);
        }
        public AugmentEntry(String name, String tier, String comps, String ko) {
            this.name = name; this.tier = tier; this.comps = comps; this.ko = ko;
        }
    }

    // Set 19: intentionally empty — no verified S/A/B/C tier list yet.
    public static final AugmentEntry[] AUGMENTS = {};

    /** True once verified Set 19 augment ratings exist. When false the UI shows
     *  a "augment tiers not loaded" notice and omits comp/exclusion advice. */
    public static boolean hasTiers(){ return AUGMENTS.length > 0; }

    // Timeless mechanics are also left empty until re-verified for Set 19.
    public static final String[] MECHANICS = {};

    // Comp priority profiles (Set 19: not loaded).
    public static final String[][] COMP_PRIORITIES = {};

    // Known exclusion / interaction rules (Set 19: not loaded).
    public static final String[] EXCLUSIONS = {};

    // General principle when nothing else applies (Set 19: no editorial text yet).
    public static final String FALLBACK = "";

    private AugmentData() {}
}
