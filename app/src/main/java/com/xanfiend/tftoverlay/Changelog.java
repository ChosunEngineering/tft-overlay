package com.xanfiend.tftoverlay;

/** Release notes shown in the app, newest first: {"version  ·  date", "what changed"}. */
final class Changelog {
    private Changelog(){}
    static final String[][] ENTRIES = {
        {"v1.99.84  ·  2026-11-23","Set 18 refresh: corrected shop odds at levels 7 to 9, updated builds and augment tiers, and a warning on those tabs whenever their data falls behind the live patch. Ready for Set 19's special 7-cost champions. Removed the enemy lobby scan, star-level reading and planner scan so the app stays focused on pool tracking and auto-buy. Cleaner launch screen."},
        {"v1.99.83  ·  2026-11-19","Reliability fixes: the bench read can no longer tap into your panel or a still-open planner, SCRY THE ENEMY gets a STOP button, switching game modes keeps unit recognition in sync, the update prompt no longer appears twice after rotating, and a few rare crashes and stuck states are gone. Leaner code under the hood."},
        {"v1.99.82  ·  2026-11-19","Updated for Set 18: Enchanted Wilds — new champion roster, pool sizes, traits, positioning roles and champion portraits."},
        {"v1.99.81  ·  2026-11-09","New EVENT option under GAME MODE for event queues that use their own champion pool. Bench reading now waits for the Team Planner to close first."},
        {"v1.99.80  ·  2026-07-18","GAME MODE switch in SETUP (Standard, Hyper Roll, Double Up, Tocker's Trials) adapts the economy and pool advice. SCRY MY BOARD now reads the bench as well as the board. SETUP is simpler: advanced options fold away behind MORE SETTINGS."},
        {"v1.99.79  ·  2026-07-18","POOL tab trait browser: filter champions by trait. The gold and XP chips now remember their position separately for portrait and landscape, so gold keeps reading correctly after you rotate or leave the game."},
        {"v1.99.77  ·  2026-07-18","Tap-free board scan: SCRY MY BOARD reads your whole board from the Team Planner — no tapping each unit. It works with both planner screens, reads champion names from the cards, and learns what each champion looks like over time."},
        {"v1.99.71  ·  2026-07-16","More reliable scanning: a measured board grid that lines up in every arena, one-tap AUTO-CALIBRATE, GRID NUDGE for fine-tuning, an alignment report, separate recognition per star level, and taps that register on devices that ignore very short presses."},
        {"v1.99.50  ·  2026-07-07","Faster scanning and correct gold readings above 99. New undo chip on the GOLD tab, quicker panels, and shortcuts from the glance bar and augment banner."},
        {"v1.99.43  ·  2026-06-26","Board scans still recognize a unit when one letter of its name is misread, and planner scans pair star levels with the right champions."},
        {"v1.99.40  ·  2026-06-26","Augment-round banner on the POOL tab, live counts in section headers, and copy buttons for your tracked champions and boards."},
        {"v1.99.36  ·  2026-06-26","Visual refresh: a glowing occult look across the overlay and the launch screen."},
        {"v1.99.34  ·  2026-06-26","POOL tracking upgrades: copies left in the pool, 2-star and 3-star progress, buy prompts, contest alerts and a sort toggle. COACH gets board items and contested-carry warnings."},
        {"v1.99.26  ·  2026-06-25","BUILDS and AUGMENTS refreshed for patch 17.6."},
        {"v1.99.21  ·  2026-06-24","GOLD tab round tools: one-tap WON / LOST, win-loss record, HP tracking, rounds until elimination, stage timeline and roll budget."},
        {"v1.99  ·  2026-06-22","One-time privacy and permissions notice on first launch. It plainly states what each permission is for and confirms there are no accounts, no analytics and no tracking, and that nothing is ever sent anywhere. Re-readable any time from SETUP. Disclosure only; no data collection was added."},
        {"v1.98  ·  2026-06-22","Passive device-integrity heads-up on SETUP: on a rooted device or an emulator it suggests installing only from the official GitHub releases. Informational only — nothing is blocked and nothing is reported; a normal phone shows nothing."},
        {"v1.97  ·  2026-06-22","Release build hardened and slimmed down. No behavior change."},
        {"v1.96  ·  2026-06-22","COACH now includes a roll check: your real chance of hitting your recommended carry if you roll at your current gold and level, with a clear ROLL / bank / HOLD call."},
        {"v1.94 - v1.95  ·  2026-06-22","NEW POSITION tab (under GUIDE). After a scan it sorts your board into a front / back / flank placement map, tells you which corner to hide your carry in and to switch corners each round, and lists the positioning fundamentals that win close rounds. Covers the full Set 17 roster."},
        {"v1.90 - v1.93  ·  2026-06-21","NEW COACH tab (under GUIDE): after a scan it recommends a comp built around your strongest carry, that carry's best items and a one-line plan, plus a NEXT MOVE econ and tempo call from your gold, level and stage. Plus reliability and launch-screen polish."},
        {"v1.86 - v1.89  ·  2026-06-21","NEW automatic set updates: a new TFT set no longer needs a new app build. The current set's champion list and pool sizes are fetched from the project's GitHub on launch and cached on your phone, with the built-in data as an offline fallback. Plus launch-screen fixes."},
        {"v1.74 - v1.85  ·  2026-06-17","NEW BUILDS tab: tap any champion to see the items that are meta on them right now, the comp they carry and a one-line tip. Real itemizers are flagged so you know who to slam items on, and each champion shows its unit tier. Plus scanning accuracy improvements."},
        {"v1.64 - v1.73  ·  2026-06-16","NEW one-pass board read and one-tap auto-update. Reads your whole board quickly without tapping every unit, adds an optional in-game HUD that keeps your gold, income and gold-to-next-level visible, and lets the app update itself from the project's GitHub — the only feature that uses the network."},
        {"v1.60 - v1.63  ·  2026-06-12","NEW auto-buy (THE HUNT): mark up to 5 champions you're chasing and the overlay buys them from the shop the moment they appear, so you can reroll freely and never miss your unit. A large on-screen STOP button controls it. Plus the in-game HUD."},
        {"v1.58 - v1.59  ·  2026-06-11","Redesigned around automatic scanning, plus a big feature update: a roll-down forecast on ODDS (your chance to find 1, 2 or 3 copies if you roll now), one-press reading of level, XP, gold and stage, per-opponent board memory, live trait synergies, a Realm of Gods tracker, remembered augments with tiers and a one-tap new-game reset. Economy math corrected to match real TFT."},
        {"v1.44 - v1.57  ·  2026-06-11","Game data refreshed for the current TFT patch, plus a long run of scanning reliability and visual polish: scanning is faster and more accurate across devices and screen shapes, with on-screen setup helpers and clearer status."},
        {"v1.31 - v1.43  ·  2026-06-09","Automatic scanning made faster and more reliable, with many device-specific fixes and smoother overlay animations."},
        {"v1.9 - v1.30  ·  2026-06-07","Automatic board and opponent scanning introduced and steadily refined — fewer taps, better accuracy, and on-screen calibration tools."},
        {"v1.6 - v1.8  ·  2026-06-03","Opponent board scanning, wider scan coverage, tighter name matching, and the occult app theme."},
        {"v1.3 - v1.5  ·  2026-06-02","Silent on-device scanning after a one-time setup, plus board, opponent and bench scan modes."},
        {"v1.1 - v1.2  ·  2026-05-31","Settings (transparency, haptics, start tab), an economy tab (interest, streak, expected income), the item builder, augment tiers, and the dark launch screen."},
        {"v1.0  ·  2026-05-30","First release: champion pool tracking with contest badges, a draggable overlay, level memory and recent champions."},
    };
}
