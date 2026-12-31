# TFT Scryer — Developer notes

Architecture, conventions, known bugs and direction for TFT Scryer.

## Git workflow

- Push to `main`.
- Commit format: `v{N}: one-line description`.
- Never `--no-verify` or force-push without a deliberate reason.
- Build validation runs in CI (GitHub Actions); local Gradle builds aren't reliable here, so lean on CI for the compile signal.

### Keep CI green (catch a red build within a commit or two)

CI is the build signal — a push succeeding is not the same as the build passing. The goal: a red build never streaks. Check the `build.yml` run status after a batch of code changes (skip docs-only commits — they can't break the Java compile). Don't stack feature commits without having seen green; once a recent code push is green, keep shipping and spot-check after the next batch. On red: read the failed job log, fix the cause, push, confirm green before more feature work. (A single compile error once rode unnoticed from v1.99.22–32 because nobody checked.) CI green = compiles + unit tests pass; releasing an installable APK is a separate goal.

## Fork specifics (Korean fork)

- **Private app:** for its owner only. There is no public Release and no in-app updater, so the app doesn't ask for the install-packages permission. Upstream `RvxDevLV/tft-overlay` (MIT) credit stays in `LICENSE` / `README.md`. The set-data sync (`RemoteData`) reads the public raw URL, so it stops working once the repo is private and the app silently keeps its bundled data; new set data then needs a new build.
- **App ID:** installs as `com.chosunengineering.tftoverlay`, so it never clashes with the upstream app. The Java package / `namespace` stays `com.xanfiend.tftoverlay`. Never hard-code the app ID: use `getPackageName()`. From adb, name the activity in full: `com.chosunengineering.tftoverlay/com.xanfiend.tftoverlay.MainActivity`.
- **Version:** `versionName` / `versionCode` in `app/build.gradle` are the only place to bump. `OverlayService.APP_VERSION` and the launch screen read them through `BuildConfig`.
- **Test APK:** `test-apk.yml` builds `tft-scryer-test.apk` (version name ends in `-test`) for every pull request and keeps it as an artifact for 30 days. It has read-only access and no secrets, so it can never publish. Each one is signed with a one-off debug key, so remove the previous test build before installing the next.
- **Signing:** the four repo secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) make every push to `main`, or a manual run of `build.yml` on any branch, build a signed release APK. It is kept as an artifact (`tft-scryer-v….apk`, 30 days) only while the repo is private, because anyone signed in to GitHub can download the artifacts of a public one. Setup: `scripts/setup_signing.ps1` on Windows, or by hand with `docs/서명키_등록_안내.md`. A single secret, `SIGNING_KEY` (`<password>.<keystore as base64>`, made on a phone), works in place of the four; `scripts/signing_env.sh` unpacks either and refuses both at once. With the same values in the environment, debug builds use that key too. Pull requests build both with a throwaway key as a check.
- **UI Koreanization:** all UI is programmatic Java, so labels use `Loc.t(english, korean)` (`Loc.ko()` = device language is Korean). English stays the fallback, so non-Korean devices and English unit tests are unchanged. Android-rendered strings (app label, accessibility description) are localized in `res/values-ko/strings.xml`; the manifest label is `@string/app_name`.
- **Set 19 status (Phase 4):** `data/setdata.json` + `SetData.java` now carry verified Set 19 "Prismatic Tour" — 94 champions in an 8-row table (empty 6-cost row, 4 seven-cost units at index 7 with bag size 9), both Akali variants as distinct keys (`Akali (K/DA)` / `Akali (True Damage)`; CDragon ko_kr name `아칼리` shared, popup trait context disambiguates), 94-name `koChamps`, the verified 32-champion `unlockable` flag table, Set 19 XP table (2/2/6/10/20/36/60/68/68) and 50 CDragon traits. Editorial tables (`ChampItemData` BIS/carry tiers, `AugmentData` S/A/B/C ratings, `ThreatData` roles/AoE/AP-AD) are intentionally EMPTY until verified Set 19 sources exist — BUILDS/COACH/AUGMENTS/POSITION show a "not loaded yet" notice instead of stale Set 18 advice. Pool/RollMath treat 7-cost as unlock-only (no normal shop odds) and do not simulate unlock-state odds modifiers yet (documented in `SetData.UNLOCKABLE`). Remaining: real-device OCR calibration, verified Set 19 BIS builds / augment tiers / positioning roles.

## Project layout

```
app/src/main/java/com/xanfiend/tftoverlay/
  OverlayService.java   — all overlay UI and scan state machine (~4 000 LOC)
  Kit.java              — the one place for colors, text sizes, buttons and icons. New screens use only this.
  SideList.java         — the always-on list beside the board + the card for one champion
  ListSpot.java         — pure math: where the list starts and how many rows fit
  Deck.java             — the deck the player picked before the game (prefs file `tft_deck`)
  DeckPage.java         — deck overview, champion picker and editor; shared by the app and the overlay
  Reference.java        — item recipes, traits, early game, positioning; shared by the app and the overlay
  SettingsTab.java      — list size, rows, window width, opacity, auto-close
  Changelog.java        — release notes shown in the app
  Pool.java             — SharedPreferences-backed pool state + pure math helpers
  ScreenScanner.java    — ML Kit OCR passes (shop / popup / bench)
  TFTAccessibilityService.java — takeScreenshot + dispatchGesture
  SetData.java          — champion names + pool sizes per cost tier (BUNDLED FALLBACK; per-set fields are non-final, overwritten by RemoteData at startup)
  RemoteData.java       — remote set-data sync: pulls data/setdata.json from GitHub on launch, caches to disk, falls back to bundled
  AugmentData.java      — augment tier ratings + comp tags
  ItemData.java         — 10-component combination matrix (55 recipes, Set 19) with Korean names
  TraitData.java        — trait breakpoints
  ChampionTemplates.java — cosine-signature Visual ID templates
  ChampItemData.java     — champion-to-item mapping + carry→comp/tier (BUILDS tab + COACH); update PATCH each patch
  CompAdvisor.java       — pure mid-game coach: board+econ → recommended comp/items + roll/level call (COACH sub-tab)
  PositionAdvisor.java   — pure positioning coach: board → front/back/flank map + carry corner + evergreen fundamentals (POSITION sub-tab)
  OpenerData.java        — evergreen early-game reference (stage arc + item-slam priority + principles); OPENER sub-tab under GUIDE
  ThreatData.java        — per-champ positioning role (FRONT/BACK/FLANK); meta-stable, per-SET refresh not per-patch
  RollMath.java          — hit-probability tables
  DeviceIntegrity.java   — passive root/emulator heuristics; SETUP heads-up only (never blocks, never reports)
  MainActivity.java      — first screen, deck, reference pages, privacy and license. Release notes live in Changelog.java (add an entry when versionName is bumped). CHANGELOG ENTRIES STAY GENERAL: describe the user-facing benefit only, never the implementation (no scan internals, OCR/health-bar/template/snapshot mechanics, crop zones, timings, coordinates, color thresholds, build-hardening specifics). Same rule for the README "Changelog" section + GitHub release notes. Keeps the "secret sauce" out of a public, decompilable APK and off the repo front page — anti-clone + anti-tamper. The DETAILED per-version record is preserved in GIT HISTORY (README.md / MainActivity.java before the v1.99.11–12 generalization) — that's our debug reference; retrieve via `git show <old-rev>:README.md`. Do not re-leak it into a tracked file.
  ScanPermActivity.java  — MediaProjection fallback (API < 30)
  ImageScanActivity.java — dev: pick a saved screenshot, run the scan pipeline on it (no TFT needed)
```

`data/setdata.json` — remote set data the app fetches on launch (champs/sizes/gods). Keep in sync with `SetData.java` bundled fallback.

## Set updates (remote data sync)

Since v1.86 a new set does **not** require an APK. Edit `data/setdata.json`, push to `main`, and the app pulls it on next launch (`RemoteData.syncAsync` → cache → applied at the *following* launch via `loadCachedOrBundled`). Network result never mutates `SetData` mid-session.

- Runtime source: `https://raw.githubusercontent.com/ChosunEngineering/tft-overlay/main/data/setdata.json` (GitHub only — preserves the updater's privacy promise).
- `SetData.java` is the **bundled fallback** (offline / pre-first-sync) — keep it current too.
- Dev tooling: `scripts/gen_setdata.py --from-cdragon` regenerates the JSON from CommunityDragon (carries over `size`/`gods`, which CDragon doesn't publish); `--validate` checks it against the same rules `RemoteData.validate()` enforces (run before committing). CDragon is a **dev-time** source only — never a runtime dependency.
- Schema: `{version, setName, patch, size[6], gods[], champs[6][], koChamps[6][]?}` — `champs[0]` empty, `champs[1..5]` per cost tier, all non-empty. Optional `koChamps` mirrors `champs` index-for-index with Korean names (absent/malformed tables are ignored, never fatal). Bad/short payloads are rejected, never overwrite the set.
- `SetData` per-set fields (`SET_NAME`, `PATCH`, `SIZE`, `CHAMPS`, `GODS`) are non-final and treated as read-only outside `RemoteData`. `Pool.invalidateData()` drops the cost cache after a swap.

## Live tools are off

Everything that reads the running game or taps for the player (pool and opponent tracking, odds from the screen, board scan, HUD chips, THE HUNT) sits behind `OverlayService.LIVE_TOOLS`, which is `false`. No screen or setting turns it on, on purpose: Riot's developer policy forbids live opponent tracking and acting for the player, and accounts can be banned for it. The code is kept as it was. `PoolTest.liveToolsStayOff` guards the flag.

The side list and its windows are hidden while a scan or a hunt runs, so champion names in the list can never be read as shop cards.

## SharedPreferences keys (Pool.java)

| Key | Default | Purpose |
|---|---|---|
| `cal_top` | 44 | board top edge (% height) |
| `cal_bot` | 72 | board bottom edge (% height) |
| `cal_bench` | 89 | bench row (% height) |
| `cal_rowf1` | 33 | first board row from front (% height) |
| `cal_rowf2` | 66 | second board row from front (% height) |
| `cal_tl/tr/bl/br` | — | landscape grid corner taps (x,y raw px) |
| `cal_opp1..7` | — | enemy-portrait tap positions for one-pass opponent scan (x,y raw px) |
| `cal_left/right` | — | landscape grid left/right edges |
| `cfg_smartnudge` | 0 | health-bar body-drop nudge (−8..+8 %) |
| `econ_gold` | 0 | tracked gold |
| `econ_streak` | 0 | win/loss streak (positive=wins, negative=losses) |
| `cfg_alpha` | 1.0 | overlay opacity |
| `cfg_haptic` | true | vibration on |
| `cfg_paneltimeout` | 30 | panel auto-close after N seconds idle (0=never) |
| `cfg_listrows` | 0 | rows the side list shows (0=as many as fit below the shop) |
| `cfg_listscale` | 100 | list and text size % |
| `cfg_panelsize` | 100 | width of the detail window % |
| `cfg_smartland` | true | after a scan, land on GOLD tab (else SETUP) |
| `cfg_devmode` | false | hidden dev tools (Scan From Image); unlock by tapping version label 7x |
| `cfg_privacy_seen` | false | first-launch privacy notice acknowledged (MainActivity) |

`pool.hasLandscapeGridCal()` — true when any of `cal_tl/tr/bl/br/cal_left/cal_right` exist.

## Known bugs / pending work

### Level OCR misses level 1 (Tocker's Trials)
Regex `[2-9]|10` cannot match "1". Returns `-1`. Fix: extend regex to `[1-9]|10` and guard the level-1 case where roll odds and XP bar don't apply. Needs a debug log line `auto-tap: gold=… level=…` from the user to confirm before patching.

### Gold/XP HUD reading wrong numbers
Need `goldXp: gold=… lvl=… xp=…/…` from logcat to diagnose OCR zone misalignment before touching zone constants.

### Hex-grid auto-calibration (hex-mesh detector)
Planned "AUTO-CALIBRATE FROM BOARD" button:
- During planning phase, teal/blue hex outlines form a connected mesh detectable via HSV threshold + connected-component analysis.
- Distance transform finds hex centers → fit 4×7 grid → save to `cal_tl/tr/bl/br`.
- Needs a clean planning-phase screenshot from the user to tune and validate the detector before implementation.
- Combat screenshots corrupt left/bottom edges (units occlude hexes) — require planning phase.

## Direction notes (decisions, so they aren't re-pitched)

- Remote/auto meta-data updates for builds/comps: **declined.** No reliable on-device source for "what pros run"; hand-maintaining item metas is unwanted upkeep. COACH/BUILDS read the bundled `ChampItemData` snapshot and may go stale — accepted limitation.
- Distribution stays GitHub-only; no ads. Automation (THE HUNT) stays in the source but is switched off, see "Live tools are off". Lobby scan, planner scan and star-level detection were removed.
- Candidate future feature: **positioning helper** (high value — positioning wins otherwise-unwinnable rounds). Depends on reading the opponent board; the evergreen/reliable part is fundamentals + rule-based counter-positioning (spread vs clump, corner the carry) keyed off slow-changing per-champ threat tags (diver/AoE/backline-access), NOT patch-specific item data.
- Deferred (big task): auto-scan that reads **every opponent in one planning phase**.

## Scan architecture

```
sigil tap → panel toggle (never stops a scan)
STOP button → only way to end Board / Auto scans

triggerPopupScan()
  ↓ takeScreenshot()  [AccessibilityService, API 30+]
  ↓ ScreenScanner.scanBitmap(MODE_POPUP)
  ↓ parsePopup() → ScanResult.detectedBoardUnit
  → applyPopupScanResult()

Auto Scan flow:
  1. detectHealthBarUnits() → unit positions
  2. Visual ID names the units it already knows; the rest are tapped and read by popup OCR
  3. Bench units: probes after the board probes, same popup OCR

THE HUNT (auto-buy):
  huntBuyNext() fires a tap; does NOT immediately call pool.add()
  huntPendingBuys.put(name, timestamp) — deferred
  handleHuntResult() at next poll: if card gone from shop → pool.add(name,1); huntBuys.add(name)
                                   if still present → log "unaffordable", discard
  HUNT_CONFIRM_MS = 900 ms settle window

injecting boolean guard:
  Set true before dispatchGesture; cleared in callback or by clearInjecting().
  HyperOS/MIUI can drop the callback → stuck true → silent tap skips.
  Calibration and teardown paths call clearInjecting() to reset it.
```

## UI constants (Kit.java)

`Kit.BASE` window, `RAISED` cards and buttons, `LINE` borders, `TEXT` / `SUB` text, `WARN` warnings, `GOOD` something switched on, `COST[]` champion cost colors. A filled white shape marks the one thing to look at. Text is never below 12 sp-equivalent and touch targets are at least 44 dp; tablets get everything 1.2 times larger.

## Version history (recent)

| Version | Change |
|---|---|
| v1.99 | First-launch privacy & permissions notice (re-openable from SETUP). v2.0 security step 3 (final) |
| v1.98 | Passive root/emulator heads-up on SETUP (DeviceIntegrity; informational, never blocks/reports). v2.0 security step 2 |
| v1.97 | R8 obfuscation + resource shrink on release build (proguard-rules.pro; ML Kit kept). First v2.0 security step |
| v1.96 | COACH roll check — Monte-Carlo P(hit carry) at current gold/level + ROLL/bank/HOLD call (RollMath) |
| v1.95 | Complete ThreatData roles for full Set 17 roster (all 62 champs front/back/flank) |
| v1.94 | POSITION sub-tab — front/back/flank map + carry corner + evergreen fundamentals (PositionAdvisor + ThreatData) |
| v1.93 | Cancel all pending overlay timers on shutdown (reliability) |
| v1.92 | Red circled hero pentacle + full-screen drawn launch background |
| v1.91 | Launch-screen occult symbols drawn as vector pentagrams (font-independent, can't tofu) |
| v1.90 | COACH tab — recommend comp/items + econ call from scanned board (CompAdvisor + ChampItemData) |
| v1.89 | Fix tofu glyphs on launch screen (tablet fonts) |
| v1.88 | SCAN FROM IMAGE moved behind hidden dev mode (tap version 7x); `cfg_devmode` |
| v1.87 | SCAN FROM IMAGE dev mode — run the scan pipeline on a saved screenshot (no game) |
| v1.86 | Remote set-data sync (RemoteData) — new sets via data/setdata.json, no APK rebuild |
| v1.85 | Fix level-1 OCR (Tocker's), fix gold fused-icon, AUTO-CALIBRATE FROM BOARD (hex mesh) |
| v1.84 | Aspect-ratio-aware fallback hex grid (no more 16:9-only dot positions) |
| v1.83 | Smart Scan dot-height nudge control + fix too-short landscape grid |
| v1.82 | THE HUNT no longer overcounts bought copies (deferred confirm) |
| v1.81 | Fix planner calibration not opening planner; sigil tap only opens panel |
| v1.80 | Sigil tap no longer cancels THE HUNT |
| v1.79 | One-tap clear of auto-buy marks |
| v1.78 | Fix bitmap leaks + planner-cal touch failsafe |
| v1.77 | Fix planner calibration skipping steps |
| v1.76 | Fix touch-blocking after scan + on orientation change |

## Constraints

- `minSdk 24` (Android 7) — `takeScreenshot` and `dispatchGesture` require API 30; guard all calls.
- All UI is programmatic Java — no XML layouts, no DI.
- ML Kit bundled (`text-recognition:16.0.1`); OCR/scan work fully offline.
- Network is GitHub-only and optional: set-data sync (`RemoteData`). App runs fully offline on bundled/cached data.
- Set updates: edit `data/setdata.json` (runtime) AND `SetData.java` (bundled fallback). See "Set updates" above.
- `lintOptions { abortOnError false }` — lint warnings do not fail the build.
