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
 *  Current data: Set 18 "Enchanted Wilds", patch 18.7 (Nov 2026).
 *  Tier placements follow public tier-list summaries (OP.GG, Blitz,
 *  PivotTFT, SeeMeta). Augment-to-comp pairings are inferred, not
 *  copied from a source, so treat them as a guide.
 *  Augment rerolls are FREE (no gold cost).
 * ============================================================
 */
public final class AugmentData {

    public static final String SET_LABEL = "Set 18 · patch 18.7";
    // Patch this data reflects; compared against the synced live patch for the OUTDATED flag.
    public static final String PATCH = "18.7";

    // ---- Per-augment tier list ----
    // Each entry: display name, tier (S/A/B/C), comma-separated comp tags ("" = universal).
    // Update every patch. Tiers are editorial; verify against current tier lists.
    public static final class AugmentEntry {
        public final String name;
        public final String tier;
        public final String comps;
        // Korean client name from CommunityDragon ko_kr.json (matched by apiName
        // within CDragon's Set 18 augment list), or null when no verified entry
        // exists. Used only to resolve Korean OCR text back to `name`.
        public final String ko;
        public AugmentEntry(String name, String tier, String comps) {
            this(name, tier, comps, null);
        }
        public AugmentEntry(String name, String tier, String comps, String ko) {
            this.name = name; this.tier = tier; this.comps = comps; this.ko = ko;
        }
    }

    public static final AugmentEntry[] AUGMENTS = {
        // --- Prismatic ---
        new AugmentEntry("Baron's Lair",          "S", "Any comp", "남작의 소굴"),                 // DA_BaronsLair
        new AugmentEntry("Spreading Roots",        "S", "Elderwood Aphelios / Khazix", "뻗어가는 뿌리"), // DA_SpreadingRoots
        new AugmentEntry("Beast Within",           "S", "Riftbeast Pebbles reroll", "내면의 야수"),   // DA_18_PrimalAugment_Nidalee
        new AugmentEntry("Epic Rolldown",          "S", "Any reroll comp", "서사적 새로고침"),      // DA_EpicRolldown
        new AugmentEntry("Booster Pack+",          "S", "Any comp", "부스터 팩+"),                  // DA_BoosterPackPlus
        new AugmentEntry("Call To Chaos",          "A", "Any comp", "혼돈의 부름"),                   // DA_CallToChaos
        new AugmentEntry("Pandora's Items 3",      "A", "Any flexible comp", "판도라의 아이템 III"), // DA_PandorasItemsIII
        new AugmentEntry("Sun and Moon",           "A", "Lunar Nidalee", "해와 달"),                 // DA_18_LunarTraitAugment
        // --- Gold ---
        new AugmentEntry("Big Grab Bag",           "S", "Any comp — 3 random components", "큰 꾸러미"), // DA_BigGrabBag
        new AugmentEntry("Explosive Growth",       "S", "Reroll comps, Elderwood", "폭발적인 성장"), // DA_ExplosiveGrowth
        new AugmentEntry("Item Grab Bag I",        "S", "Any itemized carry", "아이템 꾸러미"),      // DA_ItemGrabBag
        new AugmentEntry("Swordsmith",             "S", "Any AD or flex carry", "검 제작자"),        // TFT_Augment_ForgeSword
        new AugmentEntry("Bronze For Life II",     "A", "Best at stage 3-2", "영원한 브론즈 II"),   // DA_BronzeForLifeII
        new AugmentEntry("Component Quest",        "A", "Any carry — complete for Prismatic item", "조합 아이템 퀘스트"), // DA_ComponentQuest
        new AugmentEntry("Branching Out",          "A", "Elderwood Aphelios, Khazix", "가지 뻗기"), // DA_BranchingOut
        new AugmentEntry("Seraphim's Staff",       "A", "AP comps", "고위천사의 지팡이"),          // DA_SeraphimsStaff
        new AugmentEntry("Focused Fire",           "A", "Hunter Sivir, Aphelios", "화력 집중"),    // DA_FocusedFire
        new AugmentEntry("Gilded Steel",           "A", "AD comps", "도금 강철"),                   // DA_GildedSteel
        new AugmentEntry("Trade Sector",           "A", "Reroll comps (early econ)", "교환의 장"), // DA_TradeSector
        new AugmentEntry("Small Furry Friend",     "A", "Pebbles reroll, Sprykin Teemo", "작은 털뭉치 친구"), // DA_18_SprykinAugment
        new AugmentEntry("Portable Forge",         "A", "Any itemized carry", "휴대용 대장간"),  // DA_PortableForge
        new AugmentEntry("Pandora's Items 2",      "B", "", "판도라의 아이템 II"),                 // DA_PandorasItemsIIMinus
        new AugmentEntry("Clockwork Accelerator",  "B", "Sprykin comps", "시계태엽 윤활유"),      // DA_ClockworkAccelerator
        new AugmentEntry("Frontline Foundation",   "B", "Tank-heavy boards", "전방의 토대"),      // DA_FrontlineFoundation
        new AugmentEntry("Exclusive Customization","B", "", "특별 맞춤 설정"),                     // DA_ExclusiveCustomization
        // --- Silver ---
        new AugmentEntry("Pandora's Items 1",      "B", "", "판도라의 아이템"),                     // DA_PandorasItemsI
        new AugmentEntry("Component Grab Bag",     "B", ""),   // no Set 18 CDragon match — no Korean alias
        new AugmentEntry("Lucky Gloves",           "B", "", "행운의 장갑"),                         // DA_LuckyGloves
        new AugmentEntry("Meditation",             "B", ""),   // not in live CDragon Set 18 augments
        new AugmentEntry("Heroic Grab Bag",        "C", "", "영웅 꾸러미"),                        // DA_HeroicGrabBag
    };

    // Timeless mechanics. Verify per set.
    public static final String[] MECHANICS = {
        "Armories at 2-1, 3-2, 4-2 · 3 choices each",
        "Rerolls are FREE · 1 reroll per slot",
        "Tiers: Silver < Gold < Prismatic",
        "Can't be offered 3 econ augments at once",
        "Some augments shift your NEXT armory tier up/down",
    };

    // Comp priority profiles for Set 18 patch 18.7.
    // Each entry: comp name, then augment priority guidance.
    public static final String[][] COMP_PRIORITIES = {
        {"Adaptor Master Yi Reroll (S)", "Econ first (Spreading Roots, Epic Rolldown). After 3-star Yi, slot AD Combat. Slow-roll 7-8."},
        {"Riftbeast Pebbles Reroll (S)", "1-cost reroll. Slow-roll level 7. Beast Within is S-tier here. Econ > Combat."},
        {"Elderwood Aphelios (S)", "AD Fast 8. Elderwood trait scaling. Branching Out + Spreading Roots top picks. AD Combat > Econ."},
        {"Vanguard Morgana Fast 9 (A)", "AP carry + Vanguard tanks. Fast 9. Econ > AP Combat. Baron's Lair strong."},
        {"Hunter Sivir (A)", "AD carry Fast 8. Hunter trait. Focused Fire + Component Quest top picks."},
        {"Lunar Nidalee (A)", "AP carry. Lunar trait. AP Combat (JG, Rabadon's) > Econ. Sun and Moon is trait-specific S-tier."},
        {"Spellweaver Veigar Reroll (A)", "1-cost AP reroll. Level 6-7. Spellweaver vertical. AP Combat > econ."},
        {"Sprykin Teemo Reroll (A)", "2-cost AP reroll. Sprykin trait. Small Furry Friend is trait-specific. AP Combat > econ."},
        {"Elderwood Kha'Zix / Ezreal (A)", "AD assassin or flex ADC. Branching Out + Elderwood. Fast 8. Pivot to Ezreal if Khazix gone."},
    };

    // Known exclusion / interaction rules.
    public static final String[] EXCLUSIONS = {
        "Pandora's Items tiers 1 and 2 can both appear in the same game",
        "Big Grab Bag and Item Grab Bag share a category — usually see one per game",
        "\"Tier higher/lower\" augs change your NEXT armory's tier",
        "Trait-specific augs (Beast Within, Spreading Roots, Sun and Moon) need 4+ of that trait to pay off",
    };

    // General principle when nothing else applies.
    public static final String FALLBACK =
        "No clear comp yet? Take the strongest econ, a component grab bag, or a flexible combat aug. "
      + "Emblem augments give direction. Don't force. Play what your augs + current board + open pool allow.";

    private AugmentData() {}
}
