package com.xanfiend.tftoverlay;

import android.accessibilityservice.AccessibilityService;
import android.app.Service;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.FrameLayout;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

public class OverlayService extends Service {
    WindowManager wm;
    private View button;
    View panel;
    Pool pool;
    int level = 8; // loaded from pool in onCreate
    // which panel tab is open. 0-5 are the live tools, 10+ the pages that never
    // look at the game.
    int mode = TAB_DECK;
    static final int TAB_DECK=10, TAB_ITEMS=11, TAB_TRAITS=12, TAB_HELP=13, TAB_SETTINGS=14;
    static final int LIVE_POOL=0, LIVE_ODDS=1, LIVE_COACH=2, LIVE_GOLD=3, LIVE_SETUP=4, LIVE_BUILDS=5;
    private int lastBuiltMode = -1; // tab the panel last rendered, for scroll-to-top on switch
    // SETUP progressive disclosure: first-time users see only the setup path
    // (permissions + scan test); the ~17 tuning/calibration sections stay behind
    // one expander. Session-only — reopens collapsed.
    private boolean setupAdvanced = false;
    private boolean iconsToastShown = false; // the icons-unavailable toast pollutes scan OCR — once per session
    private Vibrator vib;
    // shown in the footer; comes from app/build.gradle, bump it there
    static final String APP_VERSION = "v" + BuildConfig.VERSION_NAME;
    // item builder: index of selected components (1-9), -1 = none
    // one-step undo for the pool grid: the inverse of the last mark + a label.
    // null when there's nothing to undo. Cleared on reset and panel-close.
    Runnable undoAction = null;
    String undoLabel = null;
    // guide tab sub-selection: 0 = augments, 1 = items
    private int guideTab = 0;
    // god tracker: which slot (1/2) is currently showing the god picker, 0 = none
    private int godPickSlot = 0;
    // probe dots overlay: shows all scan tap positions over TFT for calibration
    private View probeDotsView = null;
    private final android.os.Handler probeDotsHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    // dev: "scan from saved image" overlay (validate OCR/detection without TFT)
    private View imageScanView = null;
    private Bitmap imageScanBmp = null;
    private int devTapCount = 0; // taps on the version label toward unlocking dev tools
    // This fork links only to its own repo for releases/updates.
    private static final String RELEASES_URL = "https://github.com/ChosunEngineering/tft-overlay/releases";

    // Shop odds live in SetData so set updates stay one-file
    private static final int[][] ODDS = SetData.ODDS;
    // Older panel code uses these names; the values come from Kit so every screen matches.
    static final int VOID=Kit.BASE, BONE=Kit.TEXT, ASH=Kit.SUB, CARD=Kit.RAISED, EDGE=Kit.LINE,
        GOLD=0xFFE4EBF0, GREEN=Kit.GOOD, DIM=0xFFA9B8C3, BLOOD=0xFF4A6475, BLOODL=0xFFAFC2CF;
    static final int[] COSTC=Kit.COST;

    // chip references so we can update the count badge in place without rebuilding
    private TextView[] chipViews;
    private String[] chipNames;
    String buildSel=null; // BUILDS tab: champion whose meta items are shown

    // economy tab: held so refreshEcon() can update without rebuilding the panel
    private TextView undoBar;   // pool-grid undo control, shown only when undoAction != null
    private TextView econGoldTv, econInterestTv, econBracketTv;
    private TextView[] econLadderTvs;
    private TextView econStreakTv, econBonusTv, econIncomeTv, econBreakTv;
    private TextView econNextRoundBtn;
    private TextView econHpTv, econStageTv, econEventTv, econRollBudgetTv;
    private TextView econRoundsLeftTv, econStreakRoiTv, econLossBtnTv, econRecordTv;
    private TextView econWonBtnTv;
    private TextView econTimelineTv, econProjectedTv;
    private TextView econEfficiencyTv;
    // one-step undo for the GOLD-tab round buttons (WON / LOST / NEXT ROUND):
    // a stray tap silently rewrites gold, streak, HP, record and stage — the
    // chip restores the exact prior snapshot. Action survives panel reopen.
    Runnable econUndoAction; String econUndoLabel;
    private TextView econUndoChip;
    private int poolFilter = 0; // 0=all, 1-5=cost tier
    private String poolTraitFilter = null; // null=all; else a TraitData trait name (learned via Pool.learnTraits)
    // Last time the gold watch successfully read the pinned HUD band. A fresh
    // watch read outranks any full-screen scan's gold guess — the scan zone can
    // latch a wrong number (a scan once wrote 951 while the watch read 51).
    long lastGoldWatchOkMs = 0;
    private boolean trackingByScarcity = false;

    // hold-to-repeat gold buttons
    private final android.os.Handler goldHandler = new android.os.Handler();
    // panel auto-dismiss: close the panel after the configured timeout so it
    // never stays up through an entire planning phase without user interaction
    private final android.os.Handler panelDismissHandler = new android.os.Handler();
    private Runnable panelDismissRunnable = null;
    private Runnable goldRepeat;

    // floating button layout params promoted to field so buildSettings() can update alpha/position
    private WindowManager.LayoutParams btnLp;

    // ---- in-game HUD: two tiny draggable numbers, meant to sit right above the
    // game's own gold counter and XP/level button ----
    TextView hudGoldView, hudXpView;
    WindowManager.LayoutParams hudGoldLp, hudXpLp;
    private final android.os.Handler hudHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable hudTick;
    // panel layout params promoted for flash-free in-place refresh
    private WindowManager.LayoutParams panelLp;
    // screen scanning — result delivered from ScanPermActivity via static callbacks
    private String lastScanStatus = "";
    private TextView scanStatusTv;
    private static OverlayService _instance;
    BuildsTab buildsTab;
    Ui ui;
    private SettingsTab settingsTab;
    private GoldWatch goldWatch;
    private FastScan fastScan;
    Reference reference;
    Deck deck; DeckPage deckPage;
    private SideList side;
    private Kit kit;
    private int helpPart = 0;   // help tab: 0 = early game, 1 = positioning, 2 = augments

    // main-thread handler for scan, hunt and tap timers
    final android.os.Handler boardHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    // hunt mode: polls the shop strip ~once a second (screenshot rate limit) and
    // auto-buys any marked champion the moment it appears in the shop
    boolean huntMode = false;
    private boolean huntBusy = false; // a buy-tap sequence is in flight; skip captures
    private final java.util.List<String> huntBuys = new java.util.ArrayList<>();
    private final java.util.Map<String,Long> huntCooldown = new java.util.HashMap<>();
    // champs tapped-to-buy but not yet confirmed gone from the shop. A copy is only
    // counted into the pool once its card actually disappears, so an unaffordable
    // marked champ that keeps reappearing while you reroll at low gold (its tap does
    // nothing) no longer inflates the pool count on every poll.
    // taps awaiting confirmation: taps sent, when, and the shop as read when we decided
private static final class HuntPending {
    int taps; long tapMs; final java.util.List<String> shopBefore;
    HuntPending(long ms, java.util.List<String> shop){ tapMs=ms; shopBefore=shop; }
}
private final java.util.Map<String,HuntPending> huntPendingBuys = new java.util.HashMap<>();
private static final long HUNT_MAX_FRAME_MS = 800;   // older frames may show a re-rolled shop: never tap from them
private static final long HUNT_PENDING_MAX_MS = 3000; // an unconfirmed tap is dropped, not counted
private static final long HUNT_IDLE_MS = 60_000;      // no shop text this long = game over / left TFT
private long huntLastShopMs;
// set by dispatchTap just before onDone runs: did the gesture actually go out?
private boolean lastTapOk;
    private static final long HUNT_CONFIRM_MS = 900; // let the shop redraw before judging a tap
    // hunt shop-band auto-lock. The shop strip's position differs across devices
    // and TFT versions (top drawer vs bottom bar in landscape), and a wrong fixed
    // guess made the hunt read the board forever and never buy anything. Start
    // from the configured/orientation guess, flip to the other band after a few
    // empty polls, and lock on the first band that actually shows shop cards.
    private boolean huntBandTop = true;
    private boolean huntBandLocked = false;
    private int huntBandMisses = 0;
    private Runnable huntPollRunnable;
    // fast hunt capture: a held MediaProjection streams frames with no rate limit,
    // so the shop check runs ~3x per second instead of the accessibility API's
    // hard 1/sec screenshot ceiling. Granted via the capture dialog when arming
    // the hunt; denying it falls back to the 1/sec path automatically.
    private android.media.projection.MediaProjection huntProjection;
    private android.hardware.display.VirtualDisplay huntVd;
    private android.media.ImageReader huntReader;
    private boolean huntFast = false;    // fast capture pipeline is live
    private boolean huntOcrBusy = false; // an OCR pass is in flight; skip frames

    // fast scan: an optional, persistent MediaProjection capture (separate from
    // the hunt's) that Board Scan / Opp Scan use instead of the 1/sec
    // accessibility screenshot when the user has enabled it in Settings.
    boolean scanFastReady = false;

    // always-on gold/XP reader: periodically OCRs the bottom-right gold counter and
    // the top-left level/XP and syncs them into the HUD, so the numbers stay live
    // with no manual taps. Off by default; toggled in Settings. Uses the silent
    // accessibility screenshot at a relaxed cadence and yields to hunt/scan loops.

    // on-screen STOP button shown while the hunt or an auto-scan loop runs, so it
    // can be stopped with one obvious tap instead of finding the small floating sigil
    private View stopBtnView = null;
    private WindowManager.LayoutParams stopBtnLp = null;

    // guards against two injected gestures overlapping: on some ROMs (HyperOS/MIUI)
    // an injected tap landing while the user's own finger is mid-drag can drop the
    // real touch's release, leaving the game feeling "stuck" until it is re-touched
    private boolean injecting = false;

    // While true, dispatchTap's finish() leaves the overlays NOT_TOUCHABLE instead
    // of restoring them — set by flows that fire several taps back-to-back so the
    // async updateViewLayout flag flip isn't raced once per tap.
    private boolean overlayTouchHold = false;

    // debug scan: close panel, scan, reopen settings so user sees results
    private boolean debugScanPending = false;
    // last known screen orientation — updated in showPanel() and used by calGet/calSet
    private boolean isPortrait = false;

    // tap-to-calibrate: multi-step overlay where user taps live board units
    private int calStep = 0; // 0=idle, 1=back-left, 2=back-right, 3=front-left, 4=front-right, 5=bench
    private View calCaptureView = null;
    // recorded taps (screen px) drawn as crosshairs so any capture offset is visible
    private final java.util.List<float[]> calTapMarks = new java.util.ArrayList<>();
    private String calDebugLine = "";
    // temporary storage for steps 1-4 (committed to Pool once all 4 corners are measured)
    private int calTmpTopY = 0, calTmpTopLeft = 0, calTmpTopRight = 0;
    private int calTmpBotY = 0, calTmpBotLeft = 0;

    // adjust-grid: full-screen overlay showing the live probe grid with draggable
    // corner handles — visual calibration without blind taps
    private View gridAdjustView = null;

    private final Runnable shotHiddenWatchdog = new Runnable(){ public void run(){ setOverlayShotHidden(false); }};
    boolean setupShowAll = false; // SETUP tab: advanced sections folded away by default
    private static final String[] GAME_MODES = {"STANDARD","HYPER ROLL","DOUBLE UP","TOCKER'S","EVENT"};

    // auto-tap board scan: dispatches gestures to each hex, OCRs popup — no templates needed
    boolean autoScanPending = false;
    // bumped on every (re)start; lets late-arriving background work (duplicate-skip
    // visual ID) detect whether it still belongs to the scan that's running/just finished
    private int autoScanGeneration = 0;
    java.util.List<String> autoScanResults = new java.util.ArrayList<>();
    private int autoScanGold = -1;
    private int autoScanLevel = -1;
    private int autoScanXpCur = -1, autoScanXpNeed = -1; // XP progress from the same OCR pass
    private String autoScanStage = "";                    // stage-round from the same OCR pass
    // set when a scan suggests the previous game's data is stale (level 2-4
    // seen while the pool still has entries) — POOL tab shows a reset banner
    private boolean newGameHint = false;
    private int autoTapIndex = 0;
    private int autoTapConsecutiveMisses = 0;
    private int autoTapBoardProbeCount = 0; // index where bench probes start
    private java.util.List<int[]> autoTapProbes = new java.util.ArrayList<>();
    // board-probe indices recognized as a duplicate of an already-tapped unit
    // mid-scan (see applyAutoTapProbeResult) — skipped instead of tapped
    private java.util.Set<Integer> autoTapSkip = new java.util.HashSet<>();
    // Smart-scan resilience state:
    private boolean autoTapSmartBoard = false;     // board probes came from health-bar detection
    private boolean autoTapSwitchedToGrid = false; // mid-scan grid fallback already used
    private int autoTapNudgeStage = 0;             // 0=not retried, 1=tried lower, 2=tried higher
    private int autoTapHits = 0;                   // units identified this scan (popup or visual)
    private int autoScanVisualCount = 0;           // of which: recognized visually, no tap needed
    private int autoTapScreenH = 0;                // screen height, for the nudge distance
    private long autoScanStartMs = 0;              // for the duration in the done log
    private java.util.List<int[]> autoTapFallbackBoard = null; // occupancy-filtered grid board probes
    private java.util.List<int[]> autoTapBenchProbes = new java.util.ArrayList<>();
    private final android.os.Handler autoTapHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    // Per-probe timing. These three delays run once per probe (37+ per scan), so they
    // dominate the total scan time. Tuned for speed while leaving the popup enough time
    // to animate in before the screenshot.
    // Gesture press duration. Was 25ms — HyperOS devices accepted
    // those on nothing: calibration taps only started working at 80ms, and
    // shop-card buys (THE HUNT) and unit-popup taps are the same class of game
    // UI. 80ms is far below the game's drag/long-press thresholds, and every
    // tap cycle is screenshot-rate-limited anyway, so nothing gets slower.
    private static final int TAP_STROKE_MS   = 80;
    private static final int POPUP_WAIT_MS   = 260; // wait for the unit popup to render after the tap
    private static final int PROBE_GAP_MS    = 12;  // gap before moving to the next probe
    // Android rate-limits AccessibilityService.takeScreenshot() to one call per
    // second. Calling faster fails with ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT
    // (errorCode 3). The auto-tap loop fires a screenshot every probe, so it MUST
    // space them at least this far apart, otherwise most shots fail and their
    // champions get silently missed. 1050ms leaves a small margin over the 1000ms
    // limit. This sets the hard floor on auto-scan speed: ~1 second per unit.
    static final int MIN_SHOT_GAP_MS = 1050;
    long lastShotMs = 0;          // uptimeMillis of the most recent takeScreenshot request
    private int  autoTapOcrRetry  = 0;    // one OCR re-shot per probe when the popup is open but unread
    private int  autoTapShotRetry = 0;    // retries for the current probe when rate-limited

    // in-app debug log — last 80 lines, shown in Settings
    private static final java.util.ArrayDeque<String> scanLog = new java.util.ArrayDeque<>();
    static void addScanLog(String msg){
        android.util.Log.d("TFTScryer", msg);
        synchronized(scanLog){ scanLog.addLast(msg); if(scanLog.size()>80) scanLog.removeFirst(); }
    }
    static void clearScanLog(){ synchronized(scanLog){ scanLog.clear(); } }

    // called by TFTAccessibilityService when the foreground app changes
    static void setOverlayVisible(boolean visible){
        OverlayService s=_instance;
        if(s==null) return;
        if(!visible) new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){ public void run(){
            if(s.panel!=null) s.closePanel();
        }});
    }

    // called by TFTAccessibilityService when Android binds/unbinds the service.
    // If the SETUP panel is open it still shows the stale "stuck"/"disabled"
    // status it was built with, so rebuild it live — otherwise a user who just
    // toggled the service on comes back to a panel that still says it is off.
    static void onAccessibilityChanged(){
        OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){ public void run(){
            if(s.panel!=null && s.mode==4) s.showPanel();
        }});
    }

    static void deliverScanResult(ScreenScanner.ScanResult r){
        OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.applyScanResult(r));
    }
    static void deliverScanError(String msg){
        OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
            s.lastScanStatus="✗ "+msg;
            android.widget.Toast.makeText(s,"✗ "+msg,android.widget.Toast.LENGTH_SHORT).show();
            s.mode=4; s.showPanel();
        });
    }

    @Override public void onCreate(){
        super.onCreate();
        _instance=this;
        buildsTab=new BuildsTab(this);
        ui=new Ui(this);
        goldWatch=new GoldWatch(this);
        fastScan=new FastScan(this);
        goForeground(); // keep the process alive so the accessibility service isn't killed with it
        RemoteData.loadCachedOrBundled(this); // overlay synced set data before anything reads it
        pool = new Pool(this);
        // saved mode = EVENT → swap to the event roster before anything reads
        // SetData (falls back to standard silently when no event data is cached)
        if(pool.getGameMode()==4 && !SetData.applyEventRoster(true)) pool.setGameMode(0);
        Reference.Host host=deckHost();
        reference=new Reference(host);
        deck=new Deck(this);
        deckPage=new DeckPage(host, deck, false);
        side=new SideList(this);
        settingsTab=new SettingsTab(this);
        level = pool.getLevel();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        addButton();
        applyLiveTools();
        new Thread(new Runnable(){ public void run(){ ChampionTemplates.load(OverlayService.this); }}).start();
    }
    @Override public int onStartCommand(Intent i, int f, int id){
        goForeground(); // also covers a START_STICKY restart by the system
        // the app's own screen may have changed the deck or a setting while we were running
        deck=new Deck(this); deckPage=new DeckPage(deckHost(), deck, false);
        kit=null; rebuildList(); applyLiveTools();
        int tab=i==null ? -1 : i.getIntExtra(EXTRA_TAB, -1);
        if(tab>=0) openPanel(tab); else closePanel();
        return START_STICKY;
    }

    /** Start intent extra: which panel tab to open right away. */
    static final String EXTRA_TAB = "tab";

    private static final String NOTIF_CHANNEL = "tft_scryer_overlay";
    private static final int NOTIF_ID = 0x5C27; // "SCRY"
    private boolean isForeground = false;

    // Run as a foreground service. The overlay button and the accessibility
    // service share this process; without foreground status, aggressive ROMs
    // (Xiaomi/HyperOS especially) kill the process in the background, which tears
    // down the accessibility service and makes Android flag it "malfunctioning".
    // A quiet, low-importance ongoing notification keeps the process resident.
    private void goForeground(){
        if(isForeground) return;
        try{
            if(Build.VERSION.SDK_INT >= 26){
                android.app.NotificationManager nm=
                        (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if(nm!=null && nm.getNotificationChannel(NOTIF_CHANNEL)==null){
                    android.app.NotificationChannel ch=new android.app.NotificationChannel(
                            NOTIF_CHANNEL, Loc.t("Overlay running","오버레이 켜짐"),
                            android.app.NotificationManager.IMPORTANCE_LOW);
                    ch.setDescription(Loc.t("Keeps the list over the game.","게임 위 목록을 계속 띄워 둬요."));
                    ch.setShowBadge(false);
                    nm.createNotificationChannel(ch);
                }
            }
            Intent open=new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int piFlags=Build.VERSION.SDK_INT>=23
                    ? android.app.PendingIntent.FLAG_IMMUTABLE : 0;
            android.app.PendingIntent pi=android.app.PendingIntent.getActivity(this,0,open,piFlags);
            android.app.Notification.Builder b = Build.VERSION.SDK_INT>=26
                    ? new android.app.Notification.Builder(this, NOTIF_CHANNEL)
                    : new android.app.Notification.Builder(this);
            b.setSmallIcon(R.drawable.ic_notify)
             .setContentTitle(Loc.t("TFT Scryer is on","TFT Scryer가 켜져 있어요"))
             .setContentText(Loc.t("Tap to open the app.","누르면 앱이 열려요."))
             .setOngoing(true)
             .setContentIntent(pi);
            if(Build.VERSION.SDK_INT>=21) b.setPriority(android.app.Notification.PRIORITY_LOW);
            android.app.Notification n=b.build();
            if(Build.VERSION.SDK_INT>=34){
                startForeground(NOTIF_ID, n,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, n);
            }
            isForeground=true;
        }catch(Exception e){
            // never let a notification/FGS quirk crash the overlay — it still runs,
            // just without the extra process priority
            android.util.Log.w("TFTScryer","goForeground failed: "+e.getMessage());
        }
    }

    private int wtype(){
        return Build.VERSION.SDK_INT>=26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                         : WindowManager.LayoutParams.TYPE_PHONE;
    }
    // One-shot diagnostics dump for dev mode: build/device/screen/integrity/state/
    // calibration in a copyable block. Pure reads — useful when debugging a scan
    // issue on a specific device (or on the laptop) without attaching a debugger.
    private String devDiagnostics(){
        String vn="?"; int vc=-1;
        try{ android.content.pm.PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);
             vn=pi.versionName; vc=pi.versionCode; }catch(Exception e){}
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean acc=Build.VERSION.SDK_INT>=30 && TFTAccessibilityService.instance!=null;
        StringBuilder s=new StringBuilder();
        s.append("app ").append(APP_VERSION).append(" (name ").append(vn).append(", code ").append(vc).append(")\n");
        s.append("device ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        s.append("android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        s.append("screen ").append(dm.widthPixels).append("x").append(dm.heightPixels)
         .append(" @").append(dm.density).append("x ").append(landscape?"landscape":"portrait").append("\n");
        s.append("accessibility ").append(acc?"bound":"OFF")
         .append("  ·  root ").append(DeviceIntegrity.isRooted())
         .append("  ·  emu ").append(DeviceIntegrity.isEmulator()).append("\n");
        s.append("state  lvl ").append(pool.getLevel()).append("  gold ").append(pool.getGold())
         .append("  streak ").append(pool.getStreak());
        String st=pool.getStageRound(); s.append("  stage ").append(st.isEmpty()?"-":st).append("\n");
        s.append("cal  landscapeGrid ").append(pool.hasLandscapeGridCal())
         .append("\n");
        s.append("set  ").append(SetData.SET_NAME).append(" patch ").append(SetData.PATCH)
         .append("  builds patch ").append(ChampItemData.PATCH).append("\n");
        return s.toString();
    }

    void buzz(){ try{ if(pool.getHaptic() && vib!=null) vib.vibrate(18); }catch(Exception e){} }
    // distinct double pulse so a finished scan can be felt without looking at the screen
    @SuppressWarnings("deprecation")
    private void buzzDone(){
        try{
            if(pool.getHaptic() && vib!=null) vib.vibrate(new long[]{0,35,110,35},-1);
        }catch(Exception e){}
    }

    void schedulePanelDismiss(){
        if(panelDismissRunnable!=null) panelDismissHandler.removeCallbacks(panelDismissRunnable);
        int secs=pool.getPanelTimeout();
        if(secs==0) return;
        panelDismissRunnable=new Runnable(){ public void run(){ if(panel!=null) closePanel(); } };
        panelDismissHandler.postDelayed(panelDismissRunnable, secs*1000L);
    }
    private void cancelPanelDismiss(){
        if(panelDismissRunnable!=null){ panelDismissHandler.removeCallbacks(panelDismissRunnable); panelDismissRunnable=null; }
    }

    private Reference.Host deckHost(){
        return new Reference.Host(){
            public void rebuild(){ side.refresh(); showPanel(); }
            public boolean wide(){ return panelLp==null || panelLp.width>=kit().sz(430); }
        };
    }
    /** Sizes and drawing helpers at the user's current size setting. */
    Kit kit(){
        if(kit==null) kit=new Kit(this, pool.getListScalePct()/100f);
        return kit;
    }
    /** Real screen size in pixels, system bars included: windows are placed against this. */
    @SuppressWarnings("deprecation")
    int[] screen(){
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }
    /** Window settings every one of our windows shares: never takes the keyboard, and a
     *  touch beside it goes to the game. */
    WindowManager.LayoutParams window(int w, int h){
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(w,h,wtype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        return lp;
    }
    /** Left edge for a window of this width: right of the list if it fits, else left of it. */
    int beside(int w){
        int g=kit().dp(8), sw=screen()[0], lw=side.width();
        if(btnLp.x+lw+g+w<=sw-g) return btnLp.x+lw+g;
        if(btnLp.x-g-w>=g) return btnLp.x-g-w;
        return Math.max(0,(sw-w)/2);
    }

    // The side list is the one window that is always there; `button` is that window.
    private void addButton(){
        button=side.build();
        button.setAlpha(pool.getAlpha());
        btnLp=window(-2,-2);
        placeList();
        wm.addView(button, btnLp);
    }
    private void placeList(){
        int[] scr=screen(), home=side.home(scr[0],scr[1]);
        btnLp.x=pool.getHudPos(hudKey("list_x"), home[0]); btnLp.y=pool.getHudPos(hudKey("list_y"), home[1]);
        clampList();
    }
    private void clampList(){
        int[] scr=screen();
        btnLp.x=Math.max(0, Math.min(btnLp.x, scr[0]-side.width()));
        btnLp.y=Math.max(0, Math.min(btnLp.y, scr[1]-kit().sz(90)));
    }
    void applyAlpha(){
        for(View v : new View[]{button, panel, hudGoldView, hudXpView}) if(v!=null) v.setAlpha(pool.getAlpha());
    }
    /** Size or row count changed: draw the list again in place. */
    void rebuildList(){
        kit=null;
        boolean shown=button!=null && button.getVisibility()==View.VISIBLE;
        if(button!=null){ try{ wm.removeView(button); }catch(Exception e){} button=null; }
        addButton();
        if(!shown) button.setVisibility(View.GONE);
    }
    void resetListPosition(){
        pool.clearHudPos("list_x","list_y","hud_gx","hud_gy","hud_xx","hud_xy","stop_x","stop_y");
        placeList();
        try{ wm.updateViewLayout(button,btnLp); }catch(Exception e){}
        if(hudGoldView!=null){ removeHud(); addHud(); }
    }
    /** Hold the list's title strip to move it; let go on the X to switch the overlay off. */
    View.OnTouchListener listDrag(){
        return new View.OnTouchListener(){
            int ix,iy; float tx,ty; boolean moved;
            public boolean onTouch(View v, MotionEvent e){
                int a=e.getActionMasked();
                if(a==MotionEvent.ACTION_DOWN){ ix=btnLp.x; iy=btnLp.y; tx=e.getRawX(); ty=e.getRawY(); moved=false; return true; }
                if(a==MotionEvent.ACTION_MOVE){
                    int dx=(int)(e.getRawX()-tx), dy=(int)(e.getRawY()-ty);
                    if(!moved && Math.abs(dx)<kit().dp(6) && Math.abs(dy)<kit().dp(6)) return true;
                    if(!moved){ moved=true; side.closePop(); closePanel(); showCloseTarget(true); }
                    btnLp.x=ix+dx; btnLp.y=iy+dy;
                    try{ wm.updateViewLayout(button,btnLp); }catch(Exception ex){}
                    highlightClose(e.getRawX(), e.getRawY());
                    return true;
                }
                if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_CANCEL){
                    boolean off=moved && a==MotionEvent.ACTION_UP && overClose(e.getRawX(), e.getRawY());
                    showCloseTarget(false);
                    if(off){ stopSelf(); return true; }
                    if(moved){
                        clampList();
                        try{ wm.updateViewLayout(button,btnLp); }catch(Exception ex){}
                        pool.setHudPos(hudKey("list_x"),btnLp.x); pool.setHudPos(hudKey("list_y"),btnLp.y);
                    }
                    return true;
                }
                return false;
            }
        };
    }
    // Scans and auto-buy read champion names off the whole screen, and the list shows
    // champion names. It steps aside while one of them runs, so its own words can
    // never be taken for a shop card or a unit.
    private final android.os.Handler listBack = new android.os.Handler(android.os.Looper.getMainLooper());
    private void showList(boolean on){
        if(button!=null) button.setVisibility(on ? View.VISIBLE : View.GONE);
        if(!on) side.closePop();
    }

    // ---- live tools: everything that reads the running game or taps for the player ----
    // Kept in the source but not reachable from any screen. Riot's developer policy
    // forbids live opponent tracking and acting for the player, so there is no
    // setting for it on purpose.
    static final boolean LIVE_TOOLS = false;
    private static boolean live(){ return LIVE_TOOLS; }
    void applyLiveTools(){
        if(live()){
            if(pool.getHudEnabled()) addHud();
            if(pool.getGoldWatch()) goldWatch.startGoldWatch();
        } else {
            removeHud(); goldWatch.stopGoldWatch();
            if(huntMode) stopHuntMode(false);
            if(autoScanPending) finishAutoTapScan();
            if(scanFastReady) fastScan.releaseScanCapture();
        }
    }

    // In-game HUD: two tiny independent numbers, each draggable, meant to be
    // parked directly above the game's own counters — the gold one shows the
    // projected income next round, the XP one shows the gold still needed to
    // reach the next level. Both derive from values already tracked by scans
    // and manual corrections (no extra OCR or polling).
    private void addHud(){
        if(hudGoldView!=null) return;
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        // defaults: roughly above where TFT draws gold (bottom-right corner)
        // and the XP/level button (bottom left); the user drags them into place
        hudGoldLp=makeHudLp("hud_gx","hud_gy", dm.widthPixels*84/100, dm.heightPixels*80/100);
        hudXpLp  =makeHudLp("hud_xx","hud_xy", dm.widthPixels*2/100,  dm.heightPixels*14/100);
        hudGoldView=makeHudMini(hudGoldLp, "hud_gx","hud_gy");
        hudXpView  =makeHudMini(hudXpLp,  "hud_xx","hud_xy");
        try{ wm.addView(hudGoldView, hudGoldLp); }catch(Exception e){}
        try{ wm.addView(hudXpView, hudXpLp); }catch(Exception e){}
        refreshHud();

        hudTick=new Runnable(){ public void run(){
            refreshHud();
            hudHandler.postDelayed(this, 3000);
        }};
        hudHandler.postDelayed(hudTick, 3000);
    }
    // HUD positions are stored PER ORIENTATION ("_p" suffix in portrait). One
    // shared key let the portrait clamp overwrite the landscape spot on every
    // rotation/app-exit — and the gold watch's read band is pinned to the gold
    // chip, so the band drifted mid-screen and read junk.
    private String hudKey(String base){
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        return dm.heightPixels>dm.widthPixels ? base+"_p" : base;
    }
    private WindowManager.LayoutParams makeHudLp(String kx, String ky, int defX, int defY){
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-2,-2,wtype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.START;
        lp.x=pool.getHudPos(hudKey(kx),defX); lp.y=pool.getHudPos(hudKey(ky),defY);
        return lp;
    }
    private TextView makeHudMini(final WindowManager.LayoutParams lp,
                                 final String kx, final String ky){
        final TextView t=kit().line("", 13, Kit.TEXT, true);
        t.setBackground(kit().fill(Kit.BASE,8));
        t.setPadding(kit().dp(8),kit().dp(5),kit().dp(8),kit().dp(5));
        t.setAlpha(pool.getAlpha());
        t.setOnTouchListener(new View.OnTouchListener(){
            int ix,iy; float tx,ty;
            public boolean onTouch(View v, MotionEvent e){
                int a=e.getAction();
                if(a==MotionEvent.ACTION_DOWN){
                    ix=lp.x; iy=lp.y; tx=e.getRawX(); ty=e.getRawY();
                    return true;
                } else if(a==MotionEvent.ACTION_MOVE){
                    lp.x=ix+(int)(e.getRawX()-tx); lp.y=iy+(int)(e.getRawY()-ty);
                    try{ wm.updateViewLayout(t,lp); }catch(Exception ex){}
                    return true;
                } else if(a==MotionEvent.ACTION_UP){
                    pool.setHudPos(hudKey(kx),lp.x); pool.setHudPos(hudKey(ky),lp.y);
                    return true;
                }
                return false;
            }
        });
        return t;
    }
    private void removeHud(){
        if(hudTick!=null){ hudHandler.removeCallbacks(hudTick); hudTick=null; }
        try{ if(hudGoldView!=null) wm.removeView(hudGoldView); }catch(Exception e){}
        try{ if(hudXpView!=null) wm.removeView(hudXpView); }catch(Exception e){}
        hudGoldView=null; hudXpView=null;
    }
    // recompute HUD text from current pool state — income projection and
    // gold-to-next-level use the same math as the GOLD tab
    void refreshHud(){
        if(hudGoldView==null) return;
        int gold=pool.getGold();
        int income=Pool.expectedIncome(gold, pool.getStreak());
        // Lead with the actual tracked gold (so it can be read at a glance and
        // verified against the game's own counter right below it), then the
        // projected next-round income as a smaller suffix.
        hudGoldView.setText(Loc.t(gold+"g  +"+income, gold+"골드, 다음 +"+income));

        int lvl=pool.getLevel();
        int xpNeed=pool.getXpNeed();
        int xpCur=pool.getXpCur();
        int trustedNeed=Pool.xpToNext(lvl);
        int into=(xpNeed==trustedNeed && xpCur>=0) ? xpCur : 0;
        int goldToLvl=Pool.goldToNextLevel(lvl, into);
        hudXpView.setText(trustedNeed<=0 ? Loc.t("max","최고 레벨") : Loc.t(goldToLvl+"g to Lv "+(lvl+1), "레벨 "+(lvl+1)+"까지 "+goldToLvl+"골드"));
    }

    // ---- drag-to-close X target ----
    private View closeView;
    private int[] closeCenter = new int[]{-1,-1};
    private void showCloseTarget(boolean show){
        if(show){
            if(closeView!=null) return;
            TextView x=kit().line(Loc.t("Drop here to switch off","여기에 놓으면 꺼져요"), 15, Kit.TEXT, true);
            x.setGravity(Gravity.CENTER); x.setBackground(kit().fill(Kit.RAISED,14,Kit.TEXT));
            x.setPadding(kit().dp(24),kit().dp(18),kit().dp(24),kit().dp(18));
            closeView=x;
            WindowManager.LayoutParams clp=new WindowManager.LayoutParams(-2,-2,wtype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
            clp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL; clp.y=kit().dp(24);
            try{ wm.addView(closeView, clp); }catch(Exception ex){}
            // compute its screen center after layout
            closeView.post(new Runnable(){ public void run(){
                if(closeView==null) return;
                int[] loc=new int[2]; closeView.getLocationOnScreen(loc);
                closeCenter[0]=loc[0]+closeView.getWidth()/2;
                closeCenter[1]=loc[1]+closeView.getHeight()/2;
            }});
        } else {
            if(closeView!=null){ try{wm.removeView(closeView);}catch(Exception ex){} closeView=null; closeCenter[0]=-1; closeCenter[1]=-1; }
        }
    }
    private boolean overClose(float rx, float ry){
        if(closeCenter[0]<0) return false;
        double d=Math.hypot(rx-closeCenter[0], ry-closeCenter[1]);
        return d < kit().dp(80); // generous drop radius
    }
    private void highlightClose(float rx, float ry){
        if(closeView==null) return;
        boolean over=overClose(rx,ry);
        closeView.setBackground(over?kit().fill(Kit.TEXT,14):kit().fill(Kit.RAISED,14,Kit.TEXT));
        ((TextView)closeView).setTextColor(over?Kit.INK:Kit.TEXT);
        closeView.setScaleX(over?1.25f:1f); closeView.setScaleY(over?1.25f:1f);
    }

    void closePanel(){
        cancelPanelDismiss();
        if(panel!=null){ try{wm.removeView(panel);}catch(Exception e){} panel=null; panelLp=null; }
        if(goldRepeat!=null){ goldHandler.removeCallbacks(goldRepeat); goldRepeat=null; }
        econGoldTv=null; econInterestTv=null; econBracketTv=null;
        econLadderTvs=null; econStreakTv=null; econBonusTv=null;
        econIncomeTv=null; econBreakTv=null; econNextRoundBtn=null;
        econHpTv=null; econStageTv=null; econEventTv=null; econRollBudgetTv=null;
        econRoundsLeftTv=null; econStreakRoiTv=null; econLossBtnTv=null; econRecordTv=null;
        econWonBtnTv=null; econTimelineTv=null; econProjectedTv=null; econEfficiencyTv=null;
        econUndoChip=null; // action itself survives close/reopen
        scanStatusTv=null; buildSel=null; undoBar=null; panelScroll=null;
    }

    private long panelClosedAt; private int panelClosedMode;
    void openPanel(int tab){ side.closePop(); mode=tab; showPanel(); }
    /** The list's own buttons: a second tap on the same one closes the panel again. The
     *  panel sees that tap first, as a touch outside itself, so it may be closed already. */
    void togglePanel(int tab){
        boolean same=panelClosedMode==tab && android.os.SystemClock.uptimeMillis()-panelClosedAt<300;
        if(same || (panel!=null && mode==tab)){ closePanel(); return; }
        openPanel(tab);
    }
    private boolean liveTab(int m){ return m<TAB_DECK; }

    // The panel stands beside the list and leaves the rest of the board visible. Header
    // and tabs stay put; only the page under them scrolls.
    void showPanel(){
        int[] scr=screen();
        isPortrait = scr[1] > scr[0];
        if(liveTab(mode) && !live()) mode=TAB_DECK;
        Kit k=kit();
        econGoldTv=null; econInterestTv=null; econBracketTv=null;
        econLadderTvs=null; econStreakTv=null; econBonusTv=null;
        econIncomeTv=null; econBreakTv=null; econNextRoundBtn=null;
        econHpTv=null; econStageTv=null; econEventTv=null; econRollBudgetTv=null;
        econRoundsLeftTv=null; econStreakRoiTv=null; econLossBtnTv=null; econRecordTv=null;
        econWonBtnTv=null; econTimelineTv=null; econProjectedTv=null; econEfficiencyTv=null;
        econUndoChip=null;
        scanStatusTv=null;
        if(goldRepeat!=null){ goldHandler.removeCallbacks(goldRepeat); goldRepeat=null; }

        int g=k.dp(8), lw=side.width();
        int room=Math.max(scr[0]-btnLp.x-lw-2*g, btnLp.x-2*g);
        int want=Math.round(k.sz(560)*pool.getPanelSizePct()/100f);
        // too little space beside the list (portrait, or the list was moved): cover it instead
        int w=Math.min(want, room>=k.sz(300) ? room : scr[0]-2*g);
        int h=Math.min(scr[1]-2*g, Math.max(k.sz(560), scr[1]*6/10));

        boolean fresh=panel==null;
        if(fresh){
            LinearLayout frame=new LinearLayout(this); frame.setOrientation(LinearLayout.VERTICAL);
            frame.setBackground(k.fill(Kit.BASE,14,Kit.LINE)); frame.setClipToOutline(true);
            panel=frame; panelLp=window(w,h);
            panel.setAlpha(pool.getAlpha());
            panel.setOnTouchListener(new View.OnTouchListener(){
                public boolean onTouch(View v, MotionEvent e){
                    if(e.getAction()==MotionEvent.ACTION_OUTSIDE){
                        panelClosedAt=android.os.SystemClock.uptimeMillis(); panelClosedMode=mode;
                        closePanel(); return true;
                    }
                    return false;
                }
            });
        }
        panelLp.width=w; panelLp.height=h; panelLp.x=beside(w);
        panelLp.y=Math.max(g, Math.min(btnLp.y, scr[1]-h-g));
        LinearLayout frame=(LinearLayout)panel;
        final int keep=!fresh && mode==lastBuiltMode && panelScroll!=null ? panelScroll.getScrollY() : 0;
        frame.removeAllViews();
        frame.addView(panelHead(k), new LinearLayout.LayoutParams(-1,-2));
        frame.addView(k.rule());

        final ScrollView sv=new ScrollView(this){
            // any touch keeps the panel open a while longer
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) schedulePanelDismiss();
                return super.dispatchTouchEvent(e);
            }
        };
        panelScroll=sv;
        LinearLayout body=k.col(); body.setPadding(k.dp(14),k.dp(14),k.dp(14),k.dp(18));
        sv.addView(body);
        frame.addView(sv, new LinearLayout.LayoutParams(-1,0,1f));
        if(liveTab(mode)){
            liveTabs(body,k);
            LinearLayout old=k.col(); body.addView(old, k.wide(10));
            if(mode==LIVE_BUILDS) buildsTab.buildBuilds(old);
            else if(mode==LIVE_SETUP) buildSettings(old);
            else if(mode==LIVE_GOLD) buildEconomy(old);
            else if(mode==LIVE_COACH) buildGuide(old);
            else { levelRow(old,k); if(mode==LIVE_ODDS) buildsTab.buildSummary(old); else buildGrid(old); }
            k.tidy(old);
        }
        else if(mode==TAB_ITEMS) reference.items(body,k);
        else if(mode==TAB_TRAITS) reference.traits(body,k);
        else if(mode==TAB_HELP) buildHelp(body,k);
        else if(mode==TAB_SETTINGS) settingsTab.build(body,k);
        else deckPage.build(body,k);
        lastBuiltMode=mode;

        if(fresh){
            schedulePanelDismiss();
            try{ wm.addView(panel,panelLp); }catch(Exception e){ panel=null; panelLp=null; }
        } else {
            try{ wm.updateViewLayout(panel,panelLp); }catch(Exception e){}
            if(keep>0) sv.post(new Runnable(){ public void run(){ sv.scrollTo(0,keep); }});
        }
    }
    private ScrollView panelScroll;

    private View panelHead(Kit k){
        LinearLayout h=k.row(); h.setPadding(k.dp(8),k.dp(4),k.dp(4),0);
        int[] tabs=live() ? new int[]{TAB_DECK,TAB_ITEMS,TAB_TRAITS,TAB_HELP,LIVE_POOL,TAB_SETTINGS}
                          : new int[]{TAB_DECK,TAB_ITEMS,TAB_TRAITS,TAB_HELP,TAB_SETTINGS};
        for(final int t : tabs){
            boolean on=t==mode || (t==LIVE_POOL && liveTab(mode));
            LinearLayout b=k.col();
            TextView n=k.line(tabName(t), 14, on?Kit.TEXT:Kit.SUB, on); n.setGravity(Gravity.CENTER); n.setMinHeight(k.sz(42));
            b.addView(n, new LinearLayout.LayoutParams(-1,-2));
            View u=new View(this); u.setBackgroundColor(on?Kit.TEXT:0);
            LinearLayout.LayoutParams ul=new LinearLayout.LayoutParams(-1,k.dp(3)); ul.leftMargin=k.dp(8); ul.rightMargin=k.dp(8);
            b.addView(u, ul);
            b.setSelected(on);
            b.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                schedulePanelDismiss(); deckPage.home(); mode=t; showPanel(); }});
            h.addView(b, new LinearLayout.LayoutParams(0,-2,1f));
        }
        h.addView(k.iconButton(Kit.Icon.CLOSE, Loc.t("Close","닫기"), new View.OnClickListener(){ public void onClick(View v){ closePanel(); }}));
        return h;
    }
    private static String tabName(int t){
        switch(t){
            case TAB_DECK: return Loc.t("Deck","덱");
            case TAB_ITEMS: return Loc.t("Items","아이템");
            case TAB_TRAITS: return Loc.t("Traits","특성");
            case TAB_HELP: return Loc.t("Help","도움말");
            case TAB_SETTINGS: return Loc.t("Settings","설정");
            default: return Loc.t("Live","실시간");
        }
    }
    private void liveTabs(LinearLayout body, Kit k){
        boolean b=ChampItemData.hasAny();   // no verified builds for this set: no tab for them
        String[] n=Loc.ko()?new String[]{"풀","확률","골드","코치","스캔 설정","빌드"}:new String[]{"Pool","Odds","Gold","Coach","Scan setup","Builds"};
        int[] v={LIVE_POOL,LIVE_ODDS,LIVE_GOLD,LIVE_COACH,LIVE_SETUP,LIVE_BUILDS};
        if(!b){ n=java.util.Arrays.copyOf(n,5); v=java.util.Arrays.copyOf(v,5); }
        body.addView(k.choices(n, v, mode, new Kit.Pick(){ public void pick(int m){ mode=m; showPanel(); }}), k.wide(0));
    }
    private void levelRow(LinearLayout root, Kit k){
        String[] n=new String[7]; int[] v=new int[7];
        for(int i=0;i<7;i++){ v[i]=i+4; n[i]=""+v[i]; }
        LinearLayout r=k.row(); r.addView(k.line(Loc.t("Level","레벨"), 13, Kit.SUB, false), k.wrap(0));
        r.addView(k.choices(n, v, level, new Kit.Pick(){ public void pick(int lv){ level=lv; pool.setLevel(lv); refreshHud(); showPanel(); }}), k.grow(10));
        root.addView(r, k.wide(0));
    }
    private void buildHelp(LinearLayout root, Kit k){
        boolean aug=AugmentData.hasTiers();   // no verified augment tiers: don't offer an empty page
        String[] n=Loc.ko()?new String[]{"초반 운영","배치","증강"}:new String[]{"Early game","Positioning","Augments"};
        int[] v={0,1,2};
        if(!aug){ n=java.util.Arrays.copyOf(n,2); v=java.util.Arrays.copyOf(v,2); if(helpPart==2) helpPart=0; }
        root.addView(k.choices(n, v, helpPart, new Kit.Pick(){ public void pick(int p){ helpPart=p; showPanel(); }}), k.wide(0));
        LinearLayout page=k.col(); root.addView(page, k.wide(14));
        if(helpPart==0) reference.opening(page, k, 0);
        else if(helpPart==1) reference.positions(page, k);
        else { buildsTab.buildAugments(page); k.tidy(page); }
    }

    double rerollChance(String name){
        int cost=Pool.costOf(name); if(cost==0) return 0;
        if(cost-1 >= ODDS[level].length) return 0;
        int slot=ODDS[level][cost-1]; if(slot==0) return 0;
        int rem=pool.remaining(name); if(rem<=0) return 0;
        int total=0; for(String n:SetData.CHAMPS[cost]) total+=pool.remaining(n);
        // bench-thinning: junk units you hold are out of the pool, so the
        // effective competing total shrinks (but never below your target's own copies).
        total -= pool.getJunk(cost);
        if(total < rem) total = rem;
        if(total<=0) return 0;
        double per=(slot/100.0)*((double)rem/total);
        return 1.0-Math.pow(1.0-per,5);
    }

    // ---- FAST SCOUT GRID: tap = instant +1, long-press chip = -1, live badge ----
    private void buildGrid(LinearLayout root){
        int totalChamps=0; for(int c=1;c<SetData.CHAMPS.length;c++) totalChamps+=SetData.CHAMPS[c].length;
        chipViews=new TextView[totalChamps];
        chipNames=new String[totalChamps];
        int idx=0;

        // \u2609 new-game banner: a scan saw level 2-4 while the pool still holds
        // last game's data \u2014 offer the reset instead of silently poisoning odds
        if(newGameHint){
            LinearLayout ng=new LinearLayout(this); ng.setOrientation(LinearLayout.HORIZONTAL);
            ng.setGravity(Gravity.CENTER_VERTICAL);
            ng.setBackground(ui.box(CARD,8,GOLD,2)); ng.setPadding(12,10,12,10);
            LinearLayout.LayoutParams ngl=new LinearLayout.LayoutParams(-1,-2); ngl.setMargins(0,0,0,8); ng.setLayoutParams(ngl);
            TextView ngTv=new TextView(this);
            ngTv.setText(Loc.t("\u2609 New game? The pool still holds last game's data.", "\u2609 새 게임인가요? 풀에 지난 게임 기록이 남아 있습니다."));
            ngTv.setTextColor(GOLD); ngTv.setTextSize(11);
            ngTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
            ng.addView(ngTv);
            TextView ngYes=new TextView(this); ngYes.setText(Loc.t("RESET","초기화"));
            ngYes.setTextColor(BONE); ngYes.setTextSize(11); ngYes.setTypeface(null,android.graphics.Typeface.BOLD);
            ngYes.setBackground(ui.box(BLOOD,6,BLOODL,2)); ngYes.setPadding(18,8,18,8);
            ui.pressFeedback(ngYes);
            ngYes.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                pool.reset(); autoScanResults.clear();
                econUndoAction=null; econUndoLabel=null;
                undoAction=null; undoLabel=null;
                newGameHint=false; buzz(); refreshHud(); showPanel();
            }});
            ng.addView(ngYes);
            TextView ngNo=new TextView(this); ngNo.setText("\u2715");
            ngNo.setTextColor(ASH); ngNo.setTextSize(13); ngNo.setPadding(16,8,6,8);
            ngNo.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                newGameHint=false; showPanel();
            }});
            ng.addView(ngNo);
            root.addView(ng);
        }

        // ↶ one-step undo for an accidental mark. Lives in-place (no panel rebuild
        // on each mark) and hides itself when there's nothing to undo.
        undoBar=new TextView(this);
        undoBar.setTextColor(ASH); undoBar.setTextSize(11); undoBar.setGravity(Gravity.CENTER);
        undoBar.setPadding(0,9,0,9); undoBar.setBackground(ui.box(CARD,6,EDGE,1));
        LinearLayout.LayoutParams ubl=new LinearLayout.LayoutParams(-1,-2); ubl.setMargins(0,0,0,8); undoBar.setLayoutParams(ubl);
        undoBar.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if(undoAction!=null){ undoAction.run(); undoAction=null; undoLabel=null; buzz(); showPanel(); }
        }});
        root.addView(undoBar);
        refreshUndoBar();

        // economy glance: gold / stage / HP without switching to GOLD tab
        int glGold=pool.getGold(), glHp=pool.getHp();
        String glStage=pool.getStageRound();
        int glStageN=pool.getStageNum(), glRoundN=pool.getRoundNum();
        StringBuilder glSb=new StringBuilder(glGold+"g");
        if(!glStage.isEmpty()) glSb.append("  ·  ").append(glStage);
        glSb.append("  ·  ").append(glHp).append(" HP");
        int intr2=Pool.interest(glGold);
        if(intr2>0) glSb.append("  ·  +").append(intr2).append("g/round");
        boolean glCrit=glHp>0 && glHp<=30;
        if(glCrit) glSb.insert(0, "⚠  ");
        TextView glance=new TextView(this); glance.setText(glSb.toString());
        glance.setTextColor(glCrit?BLOODL:ASH); glance.setTextSize(10); glance.setGravity(Gravity.CENTER);
        glance.setPadding(0,4,0,6);
        // tap glance line to jump straight to the GOLD tab
        glance.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ mode=3; showPanel(); }});
        ui.pressFeedback(glance);
        root.addView(glance);
        // augment-round banner — appears on 2-1 / 3-2 / 4-2 when stage info is known
        boolean isAugNow=(glStageN==2&&glRoundN==1)||(glStageN==3&&glRoundN==2)||(glStageN==4&&glRoundN==2);
        if(isAugNow){
            int augNum=(glStageN==2)?1:(glStageN==3)?2:3;
            TextView augBnr=new TextView(this);
            augBnr.setText(Loc.t("★ Augment offer "+augNum+"/3  ·  tap for tier ratings", "★ 증강 선택 "+augNum+"/3  ·  탭하여 등급 보기"));
            augBnr.setTextColor(0xFF0A0800); augBnr.setTextSize(11);
            augBnr.setTypeface(null,android.graphics.Typeface.BOLD); augBnr.setGravity(Gravity.CENTER);
            augBnr.setBackground(ui.box(GOLD,6,GOLD,2)); augBnr.setPadding(10,8,10,8);
            LinearLayout.LayoutParams abl=new LinearLayout.LayoutParams(-1,-2); abl.setMargins(0,0,0,6); augBnr.setLayoutParams(abl);
            // tap the augment banner to open GUIDE → AUGMENTS
            augBnr.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ mode=TAB_HELP; helpPart=0; showPanel(); }});
            ui.pressFeedback(augBnr);
            root.addView(augBnr);
        }

        // tracked-champ list, sorted once and reused by every section below
        // (seenSorted allocates + sorts with per-compare map lookups — don't repeat it)
        java.util.List<String> sortedPool = pool.seenSorted();

        // contest alert: flag any tracked champ with ≥2 opponents and ≤3 copies left
        java.util.List<String> hotList = new java.util.ArrayList<>();
        for(String ch : sortedPool){
            if(pool.oppCount(ch)>=2 && pool.remaining(ch)<=3) hotList.add(ch);
        }
        if(!hotList.isEmpty()){
            StringBuilder sb=new StringBuilder(Loc.t("⚠ CONTESTED:", "⚠ 경합 중:"));
            for(int i=0;i<hotList.size();i++){
                if(i>0) sb.append(" ·");
                sb.append(" ").append(hotList.get(i)).append("(").append(pool.remaining(hotList.get(i))).append(Loc.t(" left)", "장 남음)"));
            }
            TextView alertTv=new TextView(this);
            alertTv.setText(sb.toString());
            alertTv.setTextColor(Kit.WARN); alertTv.setTextSize(11); alertTv.setGravity(Gravity.CENTER);
            alertTv.setBackground(ui.box(CARD,6,BLOODL,2)); alertTv.setPadding(10,8,10,8);
            LinearLayout.LayoutParams al=new LinearLayout.LayoutParams(-1,-2); al.setMargins(0,0,0,6); alertTv.setLayoutParams(al);
            root.addView(alertTv);
        }

        // near-2★ alert: any tracked champ 1-2 copies from 2-starring with pool copies available
        java.util.List<String> nearStar=new java.util.ArrayList<>();
        for(String ch : sortedPool){
            int sc=pool.seenCount(ch); int need=Math.max(0,3-sc);
            if(need>0 && need<=2 && pool.remaining(ch)>=need) nearStar.add(ch);
        }
        if(!nearStar.isEmpty()){
            StringBuilder nsb=new StringBuilder(Loc.t("★★ close:", "★★ 임박:"));
            for(int i=0;i<nearStar.size();i++){
                String ch=nearStar.get(i); int need=3-pool.seenCount(ch);
                if(i>0) nsb.append("  ·");
                nsb.append(" ").append(ch).append(" (").append(need).append(Loc.t(" more)", "장 더)"));
            }
            TextView nearTv=new TextView(this); nearTv.setText(nsb.toString());
            nearTv.setTextColor(GOLD); nearTv.setTextSize(11); nearTv.setGravity(Gravity.CENTER);
            nearTv.setBackground(ui.box(CARD,6,GOLD,2)); nearTv.setPadding(10,8,10,8);
            LinearLayout.LayoutParams ntl=new LinearLayout.LayoutParams(-1,-2); ntl.setMargins(0,0,0,6); nearTv.setLayoutParams(ntl);
            root.addView(nearTv);
        }

        // near-3★ alert: tracked champ 1-2 copies from 3-starring (not 5-cost, pool=9 near-impossible)
        java.util.List<String> near3Star=new java.util.ArrayList<>();
        for(String ch : sortedPool){
            int sc=pool.seenCount(ch); int need=Math.max(0,9-sc);
            if(sc>=7 && need<=2 && pool.remaining(ch)>=need && Pool.costOf(ch)<5) near3Star.add(ch);
        }
        if(!near3Star.isEmpty()){
            StringBuilder n3b=new StringBuilder(Loc.t("★★★ close:", "★★★ 임박:"));
            for(int i=0;i<near3Star.size();i++){
                String ch=near3Star.get(i); int need=9-pool.seenCount(ch);
                if(i>0) n3b.append("  ·");
                n3b.append(" ").append(ch).append(" (").append(need).append(Loc.t(" more)", "장 더)"));
            }
            TextView near3Tv=new TextView(this); near3Tv.setText(n3b.toString());
            near3Tv.setTextColor(ASH); near3Tv.setTextSize(11); near3Tv.setGravity(Gravity.CENTER);
            near3Tv.setBackground(ui.box(CARD,6,EDGE,2)); near3Tv.setPadding(10,8,10,8);
            LinearLayout.LayoutParams n3l=new LinearLayout.LayoutParams(-1,-2); n3l.setMargins(0,0,0,6); near3Tv.setLayoutParams(n3l);
            root.addView(near3Tv);
        }

        // bail alert: pinned carry has shallow pool and you're not 2-starred yet
        String pinnedName=pool.getPinned();
        if(!pinnedName.isEmpty() && pool.remaining(pinnedName)<=6 && pool.seenCount(pinnedName)<9){
            int remLeft=pool.remaining(pinnedName);
            TextView bailTv=new TextView(this);
            bailTv.setText(Loc.t("BAIL?  ·  "+pinnedName+": only "+remLeft+" left in pool  ·  not 2-starred yet", "전환?  ·  "+pinnedName+": 풀에 "+remLeft+"장뿐  ·  아직 2성 전"));
            bailTv.setTextColor(GOLD); bailTv.setTextSize(11); bailTv.setGravity(Gravity.CENTER);
            bailTv.setBackground(ui.box(CARD,6,GOLD,2)); bailTv.setPadding(10,8,10,8);
            LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(-1,-2); bl.setMargins(0,0,0,6); bailTv.setLayoutParams(bl);
            root.addView(bailTv);
        }
        // pinned carry roll-check: hit % at current gold (same math as COACH roll check)
        if(!pinnedName.isEmpty()){
            int pco=Pool.costOf(pinnedName);
            // 7-cost units (Set 19) are unlock-only: no normal shop roll odds to show
            if(pco>=1 && pco<SetData.CHAMPS.length && SetData.CHAMPS[pco].length>0 && RollMath.isRollableCost(pco)){
                int prem=pool.remaining(pinnedName);
                int ptier=0; for(String nt:SetData.CHAMPS[pco]) ptier+=pool.remaining(nt);
                ptier=Math.max(0, ptier-pool.getJunk(pco));
                int plv=pool.getLevel(); int pgold=Math.min(60,pool.getGold());
                if(prem>0 && ptier>0 && pgold>=2 && plv>=1 && plv<=10){
                    double phit=RollMath.hitChances(plv,pco,Math.min(prem,ptier),ptier,pgold,1)[0];
                    int ppct=(int)Math.round(phit*100);
                    TextView rollTv=new TextView(this);
                    rollTv.setText(Loc.t("★ "+pinnedName+": ~"+ppct+"% to hit with "+pgold+"g at Lv "+plv, "★ "+pinnedName+": Lv "+plv+", "+pgold+"g로 약 "+ppct+"% 확률"));
                    rollTv.setTextColor(ppct>=70?GREEN:ppct>=40?GOLD:ASH);
                    rollTv.setTextSize(11); rollTv.setGravity(Gravity.CENTER);
                    rollTv.setBackground(ui.box(CARD,6,ppct>=70?GREEN:ppct>=40?GOLD:EDGE,ppct>=70?2:1));
                    rollTv.setPadding(10,8,10,8);
                    LinearLayout.LayoutParams rtl=new LinearLayout.LayoutParams(-1,-2); rtl.setMargins(0,0,0,6); rollTv.setLayoutParams(rtl);
                    root.addView(rollTv);
                }
            }
        }

        // quick-access row: show tracked champs (those with seen or opp count > 0) at the
        // top so the player doesn't hunt through the grid every round
        java.util.List<String> tracked = new java.util.ArrayList<>(sortedPool);
        if(trackingByScarcity){
            java.util.Collections.sort(tracked, new java.util.Comparator<String>(){
                public int compare(String a, String b){ return pool.remaining(a)-pool.remaining(b); }
            });
        }
        if(!tracked.isEmpty()){
            // inline header with sort toggle
            LinearLayout thdr=new LinearLayout(this); thdr.setOrientation(LinearLayout.HORIZONTAL); thdr.setGravity(android.view.Gravity.CENTER_VERTICAL); thdr.setPadding(2,12,0,7);
            TextView thdrTxt=new TextView(this); thdrTxt.setText(Loc.t("◇ TRACKING ("+tracked.size()+")", "◇ 추적 중 ("+tracked.size()+")"));
            thdrTxt.setTextColor(ASH); thdrTxt.setTextSize(10); thdrTxt.setLetterSpacing(0.08f); thdrTxt.setTypeface(null,android.graphics.Typeface.BOLD);
            thdrTxt.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
            TextView tSortBtn=new TextView(this);
            tSortBtn.setText(trackingByScarcity?Loc.t("↕ scarce","↕ 희소순"):Loc.t("↕ contest","↕ 경합순"));
            tSortBtn.setTextColor(trackingByScarcity?GOLD:DIM); tSortBtn.setTextSize(10);
            tSortBtn.setPadding(8,4,8,4); tSortBtn.setBackground(ui.box(CARD,4,trackingByScarcity?GOLD:EDGE,1));
            tSortBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ trackingByScarcity=!trackingByScarcity; showPanel(); }});
            TextView tCopyBtn=new TextView(this); tCopyBtn.setText("⎘");
            tCopyBtn.setTextColor(DIM); tCopyBtn.setTextSize(12);
            tCopyBtn.setPadding(8,4,8,4); tCopyBtn.setBackground(ui.box(CARD,4,EDGE,1));
            LinearLayout.LayoutParams tcbl=new LinearLayout.LayoutParams(-2,-2); tcbl.setMargins(4,0,0,0); tCopyBtn.setLayoutParams(tcbl);
            final java.util.List<String> tCopySnap=new java.util.ArrayList<>(tracked);
            tCopyBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                StringBuilder sb=new StringBuilder();
                for(String n:tCopySnap){ if(sb.length()>0) sb.append(", "); sb.append(n).append(" x").append(pool.seenCount(n)); }
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("pool",sb.toString()));
                Toast.makeText(OverlayService.this,Loc.t("Pool list copied","풀 목록 복사됨"),Toast.LENGTH_SHORT).show();
            }});
            thdr.addView(thdrTxt); thdr.addView(tSortBtn); thdr.addView(tCopyBtn);
            root.addView(thdr);
            LinearLayout tRow=null;
            for(int ti=0;ti<tracked.size();ti++){
                if(ti%4==0){
                    tRow=new LinearLayout(this);
                    LinearLayout.LayoutParams trl=new LinearLayout.LayoutParams(-1,-2); trl.setMargins(0,ti==0?2:4,0,0); tRow.setLayoutParams(trl);
                    root.addView(tRow);
                }
                final String tn=tracked.get(ti); int fc=Pool.costOf(tn);
                LinearLayout wrapper=new LinearLayout(this);
                wrapper.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(0,-2,1f); wlp.setMargins(ti%4>0?4:0,0,0,0); wrapper.setLayoutParams(wlp);
                LinearLayout tcell=buildsTab.buildChipCell(tn, fc);
                tcell.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
                wrapper.addView(tcell);
                int remLeft=pool.remaining(tn);
                TextView remTv=new TextView(this);
                remTv.setText(remLeft==0?Loc.t("none left","남은 장 없음"):Loc.t(remLeft+" left", remLeft+"장 남음"));
                remTv.setTextColor(remLeft==0?BLOODL:remLeft<=3?BLOODL:remLeft<=6?GOLD:DIM);
                remTv.setTextSize(9); remTv.setGravity(Gravity.CENTER); remTv.setPadding(0,1,0,1);
                wrapper.addView(remTv);
                int seen2=pool.seenCount(tn); int need2=Math.max(0,3-seen2);
                if(need2>0 && need2<=2 && remLeft>=need2){
                    TextView starTv=new TextView(this);
                    starTv.setText(Loc.t(need2+" more → ★★", need2+"장 더 → ★★"));
                    starTv.setTextColor(need2==1?GOLD:ASH);
                    starTv.setTextSize(9); starTv.setGravity(Gravity.CENTER); starTv.setPadding(0,0,0,1);
                    wrapper.addView(starTv);
                    if(need2==1 && fc>0 && pool.getGold()>=fc){
                        TextView buyTv=new TextView(this); buyTv.setText(Loc.t("✓ buy now!","✓ 지금 구매!"));
                        buyTv.setTextColor(GREEN); buyTv.setTextSize(9); buyTv.setGravity(Gravity.CENTER); buyTv.setPadding(0,0,0,3);
                        wrapper.addView(buyTv);
                    }
                } else if(seen2>=9){
                    TextView star3dTv=new TextView(this);
                    star3dTv.setText(Loc.t("★★★ 3-starred","★★★ 3성 완료"));
                    star3dTv.setTextColor(GOLD);
                    star3dTv.setTextSize(9); star3dTv.setGravity(Gravity.CENTER); star3dTv.setPadding(0,0,0,3);
                    wrapper.addView(star3dTv);
                } else if(seen2>=3 && seen2<9 && fc<5){
                    int need3=9-seen2;
                    TextView star3Tv=new TextView(this);
                    star3Tv.setText(Loc.t(need3+" more → ★★★", need3+"장 더 → ★★★"));
                    star3Tv.setTextColor(need3<=2?GOLD:need3<=4?ASH:DIM);
                    star3Tv.setTextSize(9); star3Tv.setGravity(Gravity.CENTER); star3Tv.setPadding(0,0,0,3);
                    wrapper.addView(star3Tv);
                }
                tRow.addView(wrapper);
            }
            // fill last row if not full
            if(tRow!=null){ int rem=tracked.size()%4; if(rem>0) for(int k=rem;k<4;k++){ View sp=new View(this); sp.setLayoutParams(new LinearLayout.LayoutParams(0,1,1f)); tRow.addView(sp); } }
        }

        // \u26e7 THE RITE \u2014 automatic scrying is the heart of the overlay. One press
        // reads gold, level and every unit; the chips further down exist only to
        // amend the rare miss.
        boolean accAvail=Build.VERSION.SDK_INT>=31&&TFTAccessibilityService.instance!=null;
        ui.addSecHdr(root, Loc.t("\u26e7 THE RITE", "\u26e7 정찰 의식"), GOLD);
        if(!pool.getStageRound().isEmpty()){
            TextView stTv=new TextView(this);
            stTv.setText(Loc.t("last scryed at stage "+pool.getStageRound(), "마지막 스캔: "+pool.getStageRound()+" 스테이지"));
            stTv.setTextColor(DIM); stTv.setTextSize(9); stTv.setPadding(2,0,2,4);
            root.addView(stTv);
        }

        if(autoScanPending){
            int total=autoTapProbes.size(); int done=autoTapIndex;
            String prog=total>0?Loc.t(done+"/"+total+" hexes", done+"/"+total+" 칸"):Loc.t("starting...", "시작 중...");
            String label=Loc.t("\u29bf Scrying your board: "+prog+" \u00b7 tap STOP to end", "\u29bf 보드 스캔 중: "+prog+" \u00b7 중지하려면 STOP 탭");
            TextView asActive=new TextView(this); asActive.setText(label);
            asActive.setTextColor(GOLD); asActive.setTextSize(12); asActive.setGravity(Gravity.CENTER);
            asActive.setBackground(ui.box(BLOOD,6,BLOODL,2)); asActive.setPadding(0,12,0,12);
            LinearLayout.LayoutParams asal=new LinearLayout.LayoutParams(-1,-2); asal.setMargins(0,0,0,4); asActive.setLayoutParams(asal);
            root.addView(asActive);
        } else {
            LinearLayout asBtn=ritualBtn(Loc.t("\u29bf SCRY MY BOARD", "\u29bf 내 보드 스캔"),
                    Loc.t("level \u00b7 gold \u00b7 every unit", "레벨 · 골드 · 모든 유닛"),
                    accAvail?BLOOD:0xFF0D0909, accAvail?BLOODL:DIM, accAvail);
            LinearLayout.LayoutParams asl=new LinearLayout.LayoutParams(-1,-2); asl.setMargins(0,0,0,4); asBtn.setLayoutParams(asl);
            asBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                if(!accAvail){ openAccessibilitySettings(); return; }
                startAutoTapScan();
            }});
            root.addView(asBtn);

            // THE HUNT \u2014 shop watcher / auto-buy
            final java.util.List<String> huntList=pool.getHunt();
            if(huntMode){
                TextView huntActive=new TextView(this);
                huntActive.setText(Loc.t("\u2726 The hunt is on \u2014 marked champs are bought on sight \u00b7 tap the STOP button to end (the sigil just opens this panel)", "\u2726 사냥 중 \u2014 표시한 챔피언이 보이면 자동 구매 · 끝내려면 STOP 버튼 탭 (문양은 패널만 엽니다)"));
                huntActive.setTextColor(GOLD); huntActive.setTextSize(12); huntActive.setGravity(Gravity.CENTER);
                huntActive.setBackground(ui.box(BLOOD,6,GOLD,2)); huntActive.setPadding(0,12,0,12);
                LinearLayout.LayoutParams hal=new LinearLayout.LayoutParams(-1,-2); hal.setMargins(0,0,0,4); huntActive.setLayoutParams(hal);
                root.addView(huntActive);
            } else {
                String huntSub=huntList.isEmpty()
                        ? Loc.t("hold a champ's name below to mark prey", "아래에서 챔피언 이름을 길게 눌러 사냥감 지정")
                        : Loc.t("auto-buys: ", "자동 구매: ")+joinNames(huntList);
                LinearLayout huntBtn=ritualBtn(Loc.t("\u2726 BEGIN THE HUNT \u00b7 AUTO-BUY", "\u2726 사냥 시작 · 자동 구매"),huntSub,
                        accAvail&&!huntList.isEmpty()?CARD:0xFF0D0909,
                        accAvail&&!huntList.isEmpty()?GOLD:DIM, accAvail&&!huntList.isEmpty());
                LinearLayout.LayoutParams hbl=new LinearLayout.LayoutParams(-1,-2); hbl.setMargins(0,0,0,4); huntBtn.setLayoutParams(hbl);
                huntBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                    if(!accAvail){ openAccessibilitySettings(); return; }
                    startHuntMode();
                }});
                root.addView(huntBtn);
                // one-tap way to turn auto-buy OFF: clears every ✦ prey mark so the
                // hunt has nothing to buy. (Unmarking one at a time is a long-press on
                // the name, which is easy to miss — this is the obvious off switch.)
                if(!huntList.isEmpty()){
                    root.addView(ui.miniChip(Loc.t("✕ clear auto-buy marks ("+huntList.size()+")", "✕ 자동 구매 표시 해제 ("+huntList.size()+")"),
                        new View.OnClickListener(){ public void onClick(View v){
                            pool.clearHunt(); buzz();
                            Toast.makeText(OverlayService.this,Loc.t("Auto-buy off — all marks cleared","자동 구매 끔 — 표시 모두 해제"),Toast.LENGTH_SHORT).show();
                            showPanel();
                        }}));
                }
            }
            if(!huntBuys.isEmpty()){
                TextView hb=new TextView(this);
                hb.setText(Loc.t("\u2726 hunted down: ", "\u2726 사냥 완료: ")+joinNames(huntBuys));
                hb.setTextColor(GOLD); hb.setTextSize(10); hb.setPadding(2,0,2,4);
                root.addView(hb);
            }

            TextView autoHint=new TextView(this);
            autoHint.setText(Loc.t("\u2726  the rite reads gold, level and every unit by itself \u2014 nothing to type", "\u2726  골드·레벨·모든 유닛을 자동으로 읽습니다 \u2014 입력할 것이 없습니다"));
            autoHint.setTextColor(DIM); autoHint.setTextSize(9); autoHint.setGravity(Gravity.CENTER);
            autoHint.setPadding(2,0,2,6); root.addView(autoHint);

            if(!accAvail){
                TextView accHint=new TextView(this); accHint.setText(Loc.t("Enable Accessibility in SETUP tab to use scan features", "스캔 기능을 쓰려면 설정 탭에서 접근성을 켜 주세요"));
                accHint.setTextColor(DIM); accHint.setTextSize(10); accHint.setPadding(2,0,2,4); root.addView(accHint);
            }
        }

        // auto scan results
        if(!autoScanResults.isEmpty()){
        ui.addSecHdr(root, Loc.t("REVEALED · YOUR BOARD  (", "판독된 내 보드  (")+autoScanResults.size()+")", GOLD);
            if(autoScanGold>=0||autoScanLevel>=0){
                StringBuilder glSb2=new StringBuilder();
                if(autoScanLevel>=0) glSb2.append("Lv ").append(autoScanLevel);
                if(autoScanGold>=0){ if(glSb2.length()>0) glSb2.append("  ·  "); glSb2.append(autoScanGold).append("g"); }
                TextView glTv=new TextView(this); glTv.setText(glSb2.toString());
                glTv.setTextColor(BONE); glTv.setTextSize(12); glTv.setTypeface(null,android.graphics.Typeface.BOLD);
                glTv.setPadding(2,0,2,4); root.addView(glTv);
            }
            StringBuilder asrSb=new StringBuilder();
            boolean anyVisual=false;
            for(String s:autoScanResults){
                if(asrSb.length()>0) asrSb.append(" · ");
                asrSb.append(s);
                if(s.endsWith("≈")) anyVisual=true;
            }
            TextView asrTv=new TextView(this); asrTv.setText(asrSb.toString());
            asrTv.setTextColor(BONE); asrTv.setTextSize(12); asrTv.setPadding(2,0,2,4); root.addView(asrTv);
            if(anyVisual){
                TextView visHint=new TextView(this);
                visHint.setText(Loc.t("≈ = recognized by sprite, no tap needed", "≈ = 스프라이트로 자동 인식, 탭 불필요"));
                visHint.setTextColor(DIM); visHint.setTextSize(9); visHint.setPadding(2,0,2,4);
                root.addView(visHint);
            }
            root.addView(ui.miniChip(Loc.t("⎘ copy board", "⎘ 보드 복사"), new View.OnClickListener(){ public void onClick(View v){
                StringBuilder cb=new StringBuilder();
                for(String s:autoScanResults){ if(cb.length()>0) cb.append(" · "); cb.append(s); }
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("tft-board",cb.toString()));
                Toast.makeText(OverlayService.this,Loc.t("Board copied","보드 복사됨"),Toast.LENGTH_SHORT).show();
            }}));
            root.addView(ui.miniChip(Loc.t("✕ clear results", "✕ 결과 지우기"), new View.OnClickListener(){ public void onClick(View v){ autoScanResults.clear(); showPanel(); }}));
        }

        // \u2720 GRIMOIRE \u2014 the manual chips. The rite records everything by itself;
        // these remain only to amend the rare miss (a unit the scry could not
        // read, or freeing copies when a player dies).
        ui.addSecHdr(root, Loc.t("\u2720 GRIMOIRE \u00B7 CORRECTIONS", "\u2720 마법서 \u00b7 수동 보정"), GOLD);
        // full how-to card only while the grimoire is untouched (first game);
        // afterwards a single hint line keeps the tab lean
        if(pool.isEmpty()){
            LinearLayout howCard=new LinearLayout(this); howCard.setOrientation(LinearLayout.VERTICAL);
            howCard.setBackground(ui.box(CARD,8,EDGE,1)); howCard.setPadding(14,11,14,11);
            LinearLayout.LayoutParams hcl=new LinearLayout.LayoutParams(-1,-2); hcl.setMargins(0,4,0,8); howCard.setLayoutParams(hcl);
            String[] howItems=Loc.ko()?new String[]{"의식이 모두 기록합니다 \u2014 아래는 보정용입니다","이름 탭 = 본 카드 +1","숫자 배지 탭 = 카드 \u22121","\u25C9 배지 탭 = 경합 플레이어 +1","이름 길게 누르기 = \u2726 사냥감 지정 (자동 구매)"}
                    :new String[]{"The rite records all \u2014 touch these only to amend it","Tap a name = +1 copy seen","Tap the count badge = \u22121 copy","Tap the \u25C9 badge = +1 player contesting","Hold a name = mark \u2726 prey for THE HUNT (auto-buy)"};
            for(String h:howItems){
                TextView hv=new TextView(this); hv.setText("\u2726  "+h);
                hv.setTextColor(ASH); hv.setTextSize(10); hv.setPadding(0,2,0,2); hv.setLineSpacing(2,1f); howCard.addView(hv);
            }
            root.addView(howCard);
        } else {
            TextView howHint=new TextView(this);
            howHint.setText(Loc.t("tap +1 \u00B7 count badge \u22121 \u00B7 \u25C9 +1 contest \u00B7 hold = \u2726 auto-buy mark", "탭 +1 \u00b7 숫자 \u22121 \u00b7 \u25C9 경합 +1 \u00b7 길게 누르기 = \u2726 자동 구매 표시"));
            howHint.setTextColor(DIM); howHint.setTextSize(9); howHint.setPadding(2,2,2,8);
            root.addView(howHint);
        }

        // RECENT: the champs you've tapped this game, for instant re-tapping
        java.util.List<String> rec = pool.recentList();
        if(!rec.isEmpty()){
        ui.addSecHdr(root, Loc.t("RECENT", "최근"), GOLD);

            LinearLayout rrow=null;
            for(int j=0;j<rec.size();j++){
                if(j%3==0){ rrow=new LinearLayout(this); root.addView(rrow); }
                final String name=rec.get(j); final int fc=Pool.costOf(name);
                LinearLayout cell=buildsTab.buildChipCell(name, fc);
                rrow.addView(cell);
            }
            // fill the last row so cells keep even width
            if(rrow!=null){ int fillN=(3-(rec.size()%3))%3; for(int k=0;k<fillN;k++){ View sp=new View(this); sp.setLayoutParams(new LinearLayout.LayoutParams(0,1,1f)); rrow.addView(sp);} }

            TextView rdiv=new TextView(this);
            rdiv.setText("\u2766 \u00b7 \u22c6 \u00b7 \u2766 \u00b7 \u22c6 \u00b7 \u2766 \u00b7 \u22c6 \u00b7 \u2766");
            rdiv.setTextColor(EDGE); rdiv.setTextSize(9); rdiv.setGravity(Gravity.CENTER); rdiv.setPadding(0,8,0,2);
            root.addView(rdiv);
        }

        ui.pickRow(root,
            Loc.ko()?new String[]{"전체","1◈","2◈","3◈","4◈","5◈","7◈"}:new String[]{"ALL","1◈","2◈","3◈","4◈","5◈","7◈"},
            new int[]{0,1,2,3,4,5,7},
            poolFilter, 10,
            new Ui.PickSetter(){ public void pick(int v){ poolFilter=v; showPanel(); }});

        // TRAIT browser: chips for every trait the overlay has LEARNED from unit
        // popups (Pool.learnTraits) — tap one to show only that trait's champions.
        // Knowledge grows organically: a trait's chip appears once any of its
        // champions has been scried.
        java.util.Map<String,java.util.List<String>> champTraits=new java.util.HashMap<>();
        java.util.HashSet<String> knownTraits=new java.util.HashSet<>();
        for(int c=1;c<SetData.CHAMPS.length;c++) for(String n:SetData.CHAMPS[c]){
            java.util.List<String> tl=pool.traitsOf(n);
            champTraits.put(n,tl);
            knownTraits.addAll(tl);
        }
        if(poolTraitFilter!=null && !knownTraits.contains(poolTraitFilter)) poolTraitFilter=null;
        if(!knownTraits.isEmpty()){
            android.widget.HorizontalScrollView hs=new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout trow=new LinearLayout(this);
            trow.setPadding(0,8,0,4);
            hs.addView(trow);
            java.util.List<String> chips=new java.util.ArrayList<>();
            chips.add(null); // ALL
            for(String[] tr:TraitData.TRAITS) if(knownTraits.contains(tr[0])) chips.add(tr[0]);
            for(final String tr:chips){
                boolean sel = tr==null ? poolTraitFilter==null : tr.equals(poolTraitFilter);
                TextView ch=new TextView(this);
                ch.setText(tr==null?Loc.t("ALL","전체"):tr);
                ch.setTextSize(ui.ts(10));
                ch.setTextColor(sel?BONE:ASH);
                ch.setTypeface(null, sel?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
                ch.setPadding(26,10,26,10);
                ch.setBackground(ui.box(sel?BLOOD:CARD,14,sel?BLOODL:EDGE,sel?2:1));
                LinearLayout.LayoutParams chl=new LinearLayout.LayoutParams(-2,-2);
                chl.setMargins(0,0,10,0); ch.setLayoutParams(chl);
                ch.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                    poolTraitFilter=tr; showPanel();
                }});
                trow.addView(ch);
            }
            root.addView(hs);
        } else {
            TextView hint=new TextView(this);
            hint.setText(Loc.t("☆ scry champions to unlock trait filters here", "☆ 챔피언을 스캔하면 여기서 특성 필터를 쓸 수 있습니다"));
            hint.setTextColor(DIM); hint.setTextSize(ui.ts(9)); hint.setPadding(4,6,0,4);
            root.addView(hint);
        }

        // game-mode context: the pool itself is the same shared pool everywhere,
        // but what pressure applies to it differs per mode
        int gmPool=pool.getGameMode();
        if(gmPool!=0){
            TextView gmTv=new TextView(this);
            gmTv.setText(gmPool==1?Loc.t("⚔ HYPER ROLL — same shared pool · no interest, XP is automatic","⚔ 하이퍼 롤 — 같은 공유 풀 · 이자 없음, XP 자동")
                    :gmPool==2?Loc.t("⚔ DOUBLE UP — pool shared by all 8 players; your partner's copies drain it too","⚔ 더블 업 — 8명이 풀을 공유하며 파트너가 산 카드도 풀에서 빠집니다")
                    :gmPool==3?Loc.t("⚔ TOCKER'S TRIALS — PvE: no enemy players contest this pool","⚔ 토커스 트라이얼 — PvE: 이 풀을 경합하는 적 플레이어가 없습니다")
                    :Loc.t("⚔ EVENT — this mode's own champion pool (","⚔ 이벤트 — 이 모드 전용 챔피언 풀 (")+SetData.SET_NAME+")");
            gmTv.setTextColor(GOLD); gmTv.setTextSize(ui.ts(9)); gmTv.setPadding(4,4,0,6);
            root.addView(gmTv);
        }

        for(int cost=1;cost<SetData.CHAMPS.length;cost++){
        if(SetData.CHAMPS[cost].length==0) continue;
        if(poolFilter!=0 && poolFilter!=cost) continue;
        java.util.List<String> tierList=new java.util.ArrayList<>();
        for(String n:SetData.CHAMPS[cost]){
            java.util.List<String> tl=champTraits.get(n);
            if(poolTraitFilter==null || (tl!=null && tl.contains(poolTraitFilter))) tierList.add(n);
        }
        if(tierList.isEmpty()) continue;
        int tierLeft=0, unlockCt=0; for(String n:tierList){ tierLeft+=pool.remaining(n); if(SetData.isUnlockable(n)) unlockCt++; }
        ui.addSecHdr(root, cost+"-COST  ·  "+tierLeft+Loc.t(" left", "장 남음")
                +(unlockCt>0?Loc.t("  ·  "+unlockCt+" unlockable", "  ·  언락 "+unlockCt):""), COSTC[cost]);

            LinearLayout row=null;
            for(int j=0;j<tierList.size();j++){
                if(j%3==0){ row=new LinearLayout(this); root.addView(row); }
                final String name=tierList.get(j); final int fc=cost;
                if(idx<chipNames.length){ chipNames[idx]=name; idx++; }
                LinearLayout cell=buildsTab.buildChipCell(name, fc);
                row.addView(cell);
            }
            // pad the last row so cells keep even width when a filter thins a tier
            if(row!=null){ int fillN=(3-(tierList.size()%3))%3; for(int k=0;k<fillN;k++){ View sp=new View(this); sp.setLayoutParams(new LinearLayout.LayoutParams(0,1,1f)); row.addView(sp);} }
        }
        // reset pool: clears seen/opp tracking only — keeps gold, HP, streak, stage
        final TextView rp=new TextView(this); rp.setText(Loc.t("RESET POOL","풀 초기화"));
        rp.setTextColor(DIM); rp.setTextSize(12); rp.setGravity(Gravity.CENTER); rp.setPadding(0,10,0,10);
        rp.setBackground(ui.box(CARD,6,EDGE,1));
        LinearLayout.LayoutParams rpl=new LinearLayout.LayoutParams(-1,-2); rpl.setMargins(0,18,0,4); rp.setLayoutParams(rpl);
        rp.setOnClickListener(new View.OnClickListener(){
            boolean armed=false;
            public void onClick(View v){
                if(armed){ pool.resetPool(); buzz(); showPanel(); return; }
                armed=true; rp.setText(Loc.t("CONFIRM RESET POOL  (tap again)","풀 초기화 확인  (한 번 더 탭)"));
                rp.setTextColor(Kit.WARN); rp.setBackground(ui.box(CARD,6,BLOODL,2));
                rp.postDelayed(new Runnable(){ public void run(){
                    armed=false; rp.setText(Loc.t("RESET POOL","풀 초기화"));
                    rp.setTextColor(DIM); rp.setBackground(ui.box(CARD,6,EDGE,1));
                }}, 3000);
            }
        });
        root.addView(rp);

        // big done button
        Button done=new Button(this); done.setText(Loc.t("DONE","완료")); done.setAllCaps(false);
        done.setBackground(ui.box(BLOOD,6,BLOODL,2)); done.setTextColor(BONE); done.setTextSize(15); done.setTypeface(null, android.graphics.Typeface.BOLD);
        done.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ closePanel(); } });
        LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(-1,-2); dl.setMargins(0,14,0,0); done.setLayoutParams(dl);
        root.addView(done);
    }

    // unit-tier badge colour: S gold, A green, B ash, C dim
    int tierColor(String t){
        if("S".equals(t)) return GOLD;
        if("A".equals(t)) return 0xFF4E9E5A;
        if("B".equals(t)) return ASH;
        if("C".equals(t)) return DIM;
        return EDGE;
    }

    private LinearLayout ritualBtn(String title, String subtitle, int bg, int border, boolean enabled){
        LinearLayout btn=new LinearLayout(this); btn.setOrientation(LinearLayout.VERTICAL);
        btn.setGravity(Gravity.CENTER); btn.setPadding(8,16,8,14);
        btn.setBackground(ui.box(bg,8,border,enabled?2:1));
        TextView t=new TextView(this); t.setText(title);
        t.setTextColor(enabled?BONE:ASH); t.setTextSize(13); t.setGravity(Gravity.CENTER);
        t.setTypeface(null, enabled?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
        btn.addView(t);
        TextView s=new TextView(this); s.setText(subtitle);
        s.setTextColor(enabled?ASH:DIM); s.setTextSize(9); s.setGravity(Gravity.CENTER);
        s.setPadding(0,3,0,0);
        btn.addView(s);
        ui.pressFeedback(btn);
        return btn;
    }
    static String joinNames(java.util.List<String> l){
        StringBuilder sb=new StringBuilder();
        for(String s:l){ if(sb.length()>0) sb.append(", "); sb.append(s); }
        return sb.toString();
    }
    void refreshUndoBar(){
        if(undoBar==null) return;
        if(undoAction!=null){
            undoBar.setText(Loc.t("↶ undo  ", "↶ 실행 취소  ")+undoLabel);
            undoBar.setVisibility(View.VISIBLE);
        } else {
            undoBar.setVisibility(View.GONE);
        }
    }
    static String scanEntryName(String entry){
        return entry.replace(" ≈","").replace(" bench","").trim();
    }
    // ---- ECONOMY TAB ----
    private void buildEconomy(LinearLayout root){
        // modes without the standard economy get a banner instead of surgically
        // different cards — the numbers below still track, the ADVICE differs
        int gmode=pool.getGameMode();
        if(gmode==1||gmode==3){
            TextView gmb=new TextView(this);
            gmb.setText(gmode==1
                ?Loc.t("⚔ HYPER ROLL — no interest or streak gold and XP is automatic: ignore the interest & leveling advice below, gold is for rolling",
                        "⚔ 하이퍼 롤 — 이자·연승 보너스가 없고 XP가 자동입니다: 아래 이자·레벨링 조언은 무시하고 골드는 리롤에 쓰세요")
                :Loc.t("⚔ TOCKER'S TRIALS — PvE co-op: streak, HP and elimination advice below doesn't apply",
                        "⚔ 토커스 트라이얼 — PvE 협동: 아래 연승·체력·탈락 조언은 적용되지 않습니다"));
            gmb.setTextColor(GOLD); gmb.setTextSize(ui.ts(10)); gmb.setPadding(10,8,10,8);
            gmb.setBackground(ui.box(CARD,6,GOLD,1));
            LinearLayout.LayoutParams gmbl=new LinearLayout.LayoutParams(-1,-2);
            gmbl.setMargins(0,0,0,8); gmb.setLayoutParams(gmbl);
            root.addView(gmb);
        }
        int gold=pool.getGold(); int streak=pool.getStreak();
        int intr=Pool.interest(gold); int toNext=Pool.toNextBracket(gold);
        int sBonus=Pool.streakBonus(streak); int income=Pool.expectedIncome(gold,streak);

        // ⛧ the rite comes first: one press reads gold and level off the screen
        LinearLayout econScry=ritualBtn(Loc.t("⛧ SCRY GOLD & LEVEL","⛧ 골드·레벨 스캔"),Loc.t("read from the screen — nothing to type","화면에서 읽습니다 — 입력 불필요"),
                BLOOD, BLOODL, true);
        LinearLayout.LayoutParams esl=new LinearLayout.LayoutParams(-1,-2); esl.setMargins(0,4,0,10); econScry.setLayoutParams(esl);
        econScry.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ triggerScan(); }});
        root.addView(econScry);

        TextView gh=new TextView(this); gh.setText(Loc.t("◇ GOLD","◇ 골드"));
        gh.setTextColor(GOLD); gh.setTextSize(11); gh.setTypeface(null,android.graphics.Typeface.BOLD);
        gh.setLetterSpacing(0.1f); gh.setPadding(2,0,0,8);
        root.addView(gh);

        LinearLayout goldRow=new LinearLayout(this); goldRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView gMinus=makeAdjBtn("−", CARD, BLOODL);
        econGoldTv=new TextView(this); econGoldTv.setText(gold+"g");
        econGoldTv.setTextColor(GOLD); econGoldTv.setTextSize(ui.ts(28)); econGoldTv.setTypeface(null, android.graphics.Typeface.BOLD);
        econGoldTv.setGravity(Gravity.CENTER); econGoldTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        TextView gPlus=makeAdjBtn("+", CARD, BLOODL);

        // hold-to-repeat: fires immediately on DOWN, then repeats at 80ms after 350ms hold
        gPlus.setOnTouchListener(new View.OnTouchListener(){ public boolean onTouch(View v, MotionEvent e){
            int a=e.getAction();
            if(a==MotionEvent.ACTION_DOWN){
                pool.setGold(pool.getGold()+1); buzz(); refreshEcon();
                goldRepeat=new Runnable(){ public void run(){
                    pool.setGold(pool.getGold()+1); buzz(); refreshEcon();
                    goldHandler.postDelayed(this,80);
                }};
                goldHandler.postDelayed(goldRepeat,350); return true;
            } else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
                goldHandler.removeCallbacks(goldRepeat); goldRepeat=null; return true;
            }
            return false;
        }});
        gMinus.setOnTouchListener(new View.OnTouchListener(){ public boolean onTouch(View v, MotionEvent e){
            int a=e.getAction();
            if(a==MotionEvent.ACTION_DOWN){
                pool.setGold(pool.getGold()-1); buzz(); refreshEcon();
                goldRepeat=new Runnable(){ public void run(){
                    pool.setGold(pool.getGold()-1); buzz(); refreshEcon();
                    goldHandler.postDelayed(this,80);
                }};
                goldHandler.postDelayed(goldRepeat,350); return true;
            } else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
                goldHandler.removeCallbacks(goldRepeat); goldRepeat=null; return true;
            }
            return false;
        }});
        goldRow.addView(gMinus); goldRow.addView(econGoldTv); goldRow.addView(gPlus);
        root.addView(goldRow);
        TextView goldHint=new TextView(this); goldHint.setText(Loc.t("manual correction  ·  tap ±1  ·  hold to repeat","수동 보정  ·  탭 ±1  ·  길게 눌러 반복"));
        goldHint.setTextColor(DIM); goldHint.setTextSize(9); goldHint.setPadding(2,2,2,0); root.addView(goldHint);
        int curLv=pool.getLevel();
        int[] lvCosts={0,0,0,0,4,8,20,32,48,80};
        if(curLv>=4 && curLv<=9){
            TextView lvHint=new TextView(this);
            lvHint.setText(Loc.t("level up costs "+lvCosts[curLv]+"g  (Lv "+curLv+"→"+(curLv+1)+")", "레벨업 비용 "+lvCosts[curLv]+"g  (Lv "+curLv+"→"+(curLv+1)+")"));
            lvHint.setTextColor(DIM); lvHint.setTextSize(9); lvHint.setPadding(2,1,2,0); root.addView(lvHint);
        }

        // quick-set presets: snap straight to a common gold value (the interest
        // brackets + 0 for all-in) instead of holding ± across a big gap
        LinearLayout gqRow=new LinearLayout(this); gqRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams gqrl=new LinearLayout.LayoutParams(-1,-2); gqrl.setMargins(0,8,0,0); gqRow.setLayoutParams(gqrl);
        int[] presets={0,10,20,30,50};
        for(int i=0;i<presets.length;i++){
            final int pv=presets[i];
            TextView b=new TextView(this); b.setText(pv+"g");
            b.setTextColor(BONE); b.setTextSize(12); b.setGravity(Gravity.CENTER); b.setPadding(0,9,0,9);
            b.setBackground(ui.box(CARD,6,EDGE,1));
            LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(0,-2,1f); bl.setMargins(i==0?0:4,0,0,0); b.setLayoutParams(bl);
            b.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ pool.setGold(pv); buzz(); refreshEcon(); }});
            ui.pressFeedback(b);
            gqRow.addView(b);
        }
        root.addView(gqRow);
        econRollBudgetTv=new TextView(this);
        econRollBudgetTv.setTextColor(ASH); econRollBudgetTv.setTextSize(10);
        econRollBudgetTv.setPadding(2,3,2,0);
        econRollBudgetTv.setText(rollBudgetHint(gold));
        root.addView(econRollBudgetTv);

        // interest info
        LinearLayout iRow=new LinearLayout(this); iRow.setOrientation(LinearLayout.VERTICAL);
        iRow.setBackground(ui.box(CARD,6,EDGE,1)); iRow.setPadding(12,10,12,10);
        LinearLayout.LayoutParams irl=new LinearLayout.LayoutParams(-1,-2); irl.setMargins(0,10,0,0); iRow.setLayoutParams(irl);
        TextView iLbl=new TextView(this); iLbl.setText(Loc.t("INTEREST","이자"));
        iLbl.setTextColor(ASH); iLbl.setTextSize(10); iLbl.setLetterSpacing(0.08f); iRow.addView(iLbl);
        econInterestTv=new TextView(this); econInterestTv.setText(Loc.t("+"+intr+"g per round", "+"+intr+"g / 라운드"));
        econInterestTv.setTextColor(BONE); econInterestTv.setTextSize(17); econInterestTv.setTypeface(null, android.graphics.Typeface.BOLD); iRow.addView(econInterestTv);
        econBracketTv=new TextView(this); econBracketTv.setText(gold>=50?Loc.t("max interest (50g+)","최대 이자 (50g+)"):Loc.t("+"+toNext+"g to next bracket", "다음 구간까지 +"+toNext+"g"));
        econBracketTv.setTextColor(gold>=50?GOLD:toNext<=2?GOLD:ASH); econBracketTv.setTextSize(11); iRow.addView(econBracketTv);
        econEfficiencyTv=new TextView(this); econEfficiencyTv.setTextSize(11); econEfficiencyTv.setPadding(0,3,0,0);
        int effOverhead=gold>=50?gold-50:gold%10;
        if(effOverhead>0){ econEfficiencyTv.setText(gold>=50?Loc.t(effOverhead+"g above cap — spend freely", "한도 초과 "+effOverhead+"g — 자유롭게 쓰세요"):Loc.t(effOverhead+"g overhead — safe to spend without losing bracket", "여유 "+effOverhead+"g — 구간 유지하고 써도 됩니다")); econEfficiencyTv.setTextColor(GREEN); econEfficiencyTv.setVisibility(View.VISIBLE); }
        else { econEfficiencyTv.setVisibility(View.GONE); }
        iRow.addView(econEfficiencyTv);
        TextView intrExplain=new TextView(this); intrExplain.setText(Loc.t("1g interest per 10g saved  ·  max 5g per round","10g마다 이자 1g  ·  라운드 최대 5g"));
        intrExplain.setTextColor(DIM); intrExplain.setTextSize(10); intrExplain.setPadding(0,4,0,0); iRow.addView(intrExplain);
        // interest ladder dots: 10 / 20 / 30 / 40 / 50
        LinearLayout ladder=new LinearLayout(this); ladder.setPadding(0,8,0,0);
        int[] brackets={10,20,30,40,50};
        econLadderTvs=new TextView[5];
        for(int i=0;i<5;i++){
            int b=brackets[i]; boolean reached=gold>=b; boolean cur=(gold/10)*10==b||(b==50&&gold>=50);
            TextView dot=new TextView(this); dot.setGravity(Gravity.CENTER);
            dot.setText(b+"g"); dot.setTextSize(10);
            dot.setTextColor(reached?GOLD:EDGE);
            dot.setTypeface(null, cur?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
            dot.setBackground(ui.box(reached?CARD:CARD,4,reached?GOLD:EDGE,reached?2:1));
            dot.setPadding(6,4,6,4);
            LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(0,-2,1f); dl.setMargins(2,0,2,0); dot.setLayoutParams(dl);
            econLadderTvs[i]=dot; ladder.addView(dot);
        }
        iRow.addView(ladder); root.addView(iRow);

        // streak row
        ui.addSecHdr(root, Loc.t("STREAK","연승/연패"), GOLD);

        LinearLayout streakRow=new LinearLayout(this); streakRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sL=makeAdjBtn("L", BLOOD, BONE);
        sL.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            int s=pool.getStreak(); pool.setStreak(s>0?-1:s-1); buzz(); refreshEcon();
        }});
        econStreakTv=new TextView(this);
        String sText = streak==0?"—":Math.abs(streak)+(streak>0?"W":"L");
        int sColor = streak>0?GREEN:(streak<0?BLOODL:ASH);
        econStreakTv.setText(sText); econStreakTv.setTextColor(sColor);
        econStreakTv.setTextSize(ui.ts(24)); econStreakTv.setTypeface(null, android.graphics.Typeface.BOLD);
        econStreakTv.setGravity(Gravity.CENTER); econStreakTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        // tap the number to flip the streak sign (W↔L) — one-tap fix for a misclick
        econStreakTv.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            int s=pool.getStreak(); if(s!=0){ pool.setStreak(-s); buzz(); refreshEcon(); }
        }});
        TextView sW=makeAdjBtn("W", CARD, GREEN);
        sW.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            int s=pool.getStreak(); pool.setStreak(s<0?1:s+1); buzz(); refreshEcon();
        }});
        streakRow.addView(sL); streakRow.addView(econStreakTv); streakRow.addView(sW);
        root.addView(streakRow);
        econBonusTv=new TextView(this);
        econBonusTv.setTextColor(sBonus>0?ASH:DIM); econBonusTv.setTextSize(11); econBonusTv.setPadding(2,4,2,0);
        econBonusTv.setText(streakHint(streak,sBonus)); econBonusTv.setVisibility(View.VISIBLE);
        root.addView(econBonusTv);
        econStreakRoiTv=new TextView(this);
        econStreakRoiTv.setTextColor(DIM); econStreakRoiTv.setTextSize(10); econStreakRoiTv.setPadding(2,2,2,0);
        int streakRoi=Pool.totalStreakGold(streak);
        if(streakRoi>0){ econStreakRoiTv.setText(Loc.t("earned "+streakRoi+"g this streak", "이번 연속에서 "+streakRoi+"g 획득")); econStreakRoiTv.setVisibility(View.VISIBLE); }
        else { econStreakRoiTv.setVisibility(View.GONE); }
        root.addView(econStreakRoiTv);
        TextView streakScale=new TextView(this); streakScale.setText(Loc.t("2+ streak = +1g  ·  4+ = +2g  ·  6+ = +3g","2연속+ = +1g  ·  4+ = +2g  ·  6+ = +3g"));
        streakScale.setTextColor(DIM); streakScale.setTextSize(10); streakScale.setPadding(2,2,2,0); root.addView(streakScale);
        TextView streakWhy=new TextView(this); streakWhy.setText(Loc.t("streak isn't readable as text — set by hand  ·  tap to flip W↔L","연승은 텍스트로 읽지 못합니다 — 직접 설정  ·  탭하면 승↔패 전환"));
        streakWhy.setTextColor(DIM); streakWhy.setTextSize(9); streakWhy.setPadding(2,2,2,0); root.addView(streakWhy);

        // expected income card
        LinearLayout incCard=new LinearLayout(this); incCard.setOrientation(LinearLayout.VERTICAL);
        incCard.setBackground(ui.box(CARD,6,BLOODL,2)); incCard.setPadding(14,12,14,12);
        LinearLayout.LayoutParams icl=new LinearLayout.LayoutParams(-1,-2); icl.setMargins(0,14,0,0); incCard.setLayoutParams(icl);
        TextView icH=new TextView(this); icH.setText(Loc.t("EXPECTED NEXT ROUND","예상 다음 라운드 수입"));
        icH.setTextColor(ASH); icH.setTextSize(10); icH.setLetterSpacing(0.08f); incCard.addView(icH);
        econIncomeTv=new TextView(this); econIncomeTv.setText(income+"g");
        econIncomeTv.setTextColor(GOLD); econIncomeTv.setTextSize(ui.ts(28)); econIncomeTv.setTypeface(null, android.graphics.Typeface.BOLD); incCard.addView(econIncomeTv);
        econBreakTv=new TextView(this); econBreakTv.setText(Loc.t("5 base  +  "+intr+"g interest  +  "+sBonus+"g streak"+(streak>0?"  +  1g win":""), "기본 5  +  이자 "+intr+"g  +  연속 "+sBonus+"g"+(streak>0?"  +  승리 1g":"")));
        econBreakTv.setTextColor(ASH); econBreakTv.setTextSize(11); incCard.addView(econBreakTv);
        econProjectedTv=new TextView(this);
        econProjectedTv.setText(Loc.t("~"+(gold+income*2)+"g in 2r  ·  ~"+(gold+income*4)+"g in 4r", "2라운드 후 ~"+(gold+income*2)+"g  ·  4라운드 후 ~"+(gold+income*4)+"g"));
        econProjectedTv.setTextColor(DIM); econProjectedTv.setTextSize(10); incCard.addView(econProjectedTv);
        root.addView(incCard);
        econNextRoundBtn=new TextView(this);
        econNextRoundBtn.setText(Loc.t("→ NEXT ROUND  +"+income+"g", "→ 다음 라운드  +"+income+"g"));
        econNextRoundBtn.setTextColor(GOLD); econNextRoundBtn.setTextSize(14); econNextRoundBtn.setGravity(Gravity.CENTER);
        econNextRoundBtn.setBackground(ui.box(CARD,6,GOLD,2)); econNextRoundBtn.setPadding(0,14,0,14);
        LinearLayout.LayoutParams nrl=new LinearLayout.LayoutParams(-1,-2); nrl.setMargins(0,8,0,0); econNextRoundBtn.setLayoutParams(nrl);
        econNextRoundBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            armEconUndo(Loc.t("next round","다음 라운드"));
            int g=pool.getGold(), s=pool.getStreak();
            pool.setGold(g+Pool.expectedIncome(g,s)); advanceRound(1); buzz(); refreshEcon();
        }});
        root.addView(econNextRoundBtn);

        // ✦ ROUND RESULT — one tap handles income + streak + stage + HP (loss only)
        ui.addSecHdr(root, Loc.t("ROUND RESULT","라운드 결과"), ASH);
        LinearLayout resultRow=new LinearLayout(this);
        LinearLayout.LayoutParams rrl=new LinearLayout.LayoutParams(-1,-2); rrl.setMargins(0,4,0,0); resultRow.setLayoutParams(rrl);
        TextView wonBtn=new TextView(this); wonBtn.setText(Loc.t("✓  WON  +"+income+"g", "✓  승리  +"+income+"g"));
        wonBtn.setTextColor(0xFF0A1A0A); wonBtn.setTextSize(14); wonBtn.setGravity(Gravity.CENTER);
        wonBtn.setTypeface(null,android.graphics.Typeface.BOLD);
        wonBtn.setBackground(ui.box(GREEN,8,GREEN,2)); wonBtn.setPadding(0,16,0,16);
        LinearLayout.LayoutParams wl=new LinearLayout.LayoutParams(0,-2,1f); wonBtn.setLayoutParams(wl);
        wonBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            armEconUndo(Loc.t("won","승리"));
            int g=pool.getGold(), s=pool.getStreak();
            pool.setGold(g+Pool.expectedIncome(g,s));
            pool.setStreak(s<0?1:s+1);
            pool.setWins(pool.getWins()+1);
            advanceRound(1); buzz(); refreshEcon();
        }});
        ui.pressFeedback(wonBtn);
        econWonBtnTv=wonBtn;
        TextView lostBtn=new TextView(this); lostBtn.setText(Loc.t("✗  LOST","✗  패배"));
        lostBtn.setTextColor(Kit.WARN); lostBtn.setTextSize(14); lostBtn.setGravity(Gravity.CENTER);
        lostBtn.setTypeface(null,android.graphics.Typeface.BOLD);
        lostBtn.setBackground(ui.box(CARD,8,BLOODL,2)); lostBtn.setPadding(0,16,0,16);
        LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(0,-2,1f); ll.setMargins(8,0,0,0); lostBtn.setLayoutParams(ll);
        lostBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            armEconUndo(Loc.t("lost","패배"));
            int g=pool.getGold(), s=pool.getStreak();
            pool.setGold(g+Pool.expectedIncome(g,s));
            int stg=pool.getStageNum(); int[] sd=SetData.STAGE_BASE_DMG;
            pool.setHp(pool.getHp()-sd[Math.min(stg,sd.length-1)]);
            pool.setStreak(s>0?-1:s-1);
            pool.setLosses(pool.getLosses()+1);
            advanceRound(1); buzz(); refreshEcon();
        }});
        ui.pressFeedback(lostBtn);
        resultRow.addView(wonBtn); resultRow.addView(lostBtn);
        root.addView(resultRow);
        TextView resultHint=new TextView(this);
        resultHint.setText(Loc.t("gold + streak + stage in one tap  ·  LOST also deducts HP", "골드·연승·스테이지 한 번에 처리  ·  패배는 체력도 차감"));
        resultHint.setTextColor(DIM); resultHint.setTextSize(9); resultHint.setPadding(2,3,2,0); root.addView(resultHint);
        econRecordTv=new TextView(this);
        int initW=pool.getWins(), initL=pool.getLosses();
        int initTotal=initW+initL;
        if(initTotal>0){
            econRecordTv.setText(Loc.t(initW+"W  "+initL+"L  this game  ("+(initTotal>0?Math.round(100f*initW/initTotal)+"% winrate":"—")+")", "이번 게임 "+initW+"승 "+initL+"패  ("+(initTotal>0?Math.round(100f*initW/initTotal)+"% 승률":"—")+")"));
            econRecordTv.setVisibility(View.VISIBLE);
        } else { econRecordTv.setVisibility(View.GONE); }
        econRecordTv.setTextColor(ASH); econRecordTv.setTextSize(11); econRecordTv.setGravity(Gravity.CENTER);
        econRecordTv.setPadding(0,5,0,0); root.addView(econRecordTv);

        // ↶ undo chip for a misclicked round button — hidden until one is tapped
        econUndoChip=new TextView(this);
        econUndoChip.setTextColor(ASH); econUndoChip.setTextSize(11); econUndoChip.setGravity(Gravity.CENTER);
        econUndoChip.setBackground(ui.box(CARD,6,EDGE,1)); econUndoChip.setPadding(0,9,0,9);
        LinearLayout.LayoutParams eul=new LinearLayout.LayoutParams(-1,-2); eul.setMargins(0,6,0,0); econUndoChip.setLayoutParams(eul);
        econUndoChip.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if(econUndoAction==null) return;
            econUndoAction.run(); econUndoAction=null; econUndoLabel=null;
            buzz(); refreshEcon();
        }});
        ui.pressFeedback(econUndoChip);
        root.addView(econUndoChip);
        refreshEconUndo();

        // ◇ STAGE / ROUND — upcoming augments and carousels
        int stgNow=pool.getStageNum(), rndNow=pool.getRoundNum();
        ui.addSecHdr(root, Loc.t("STAGE","스테이지"), ASH);
        LinearLayout stgRow=new LinearLayout(this); stgRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams strl=new LinearLayout.LayoutParams(-1,-2); strl.setMargins(0,4,0,0); stgRow.setLayoutParams(strl);
        TextView sPrev=makeAdjBtn("◀",CARD,ASH); sPrev.setLayoutParams(new LinearLayout.LayoutParams(80,-2));
        econStageTv=new TextView(this); econStageTv.setText(stgNow>0?stgNow+"-"+rndNow:"?");
        econStageTv.setTextColor(BONE); econStageTv.setTextSize(ui.ts(22)); econStageTv.setTypeface(null,android.graphics.Typeface.BOLD);
        econStageTv.setGravity(Gravity.CENTER); econStageTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        TextView sNext=makeAdjBtn("▶",CARD,ASH); sNext.setLayoutParams(new LinearLayout.LayoutParams(80,-2));
        sPrev.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ advanceRound(-1); buzz(); refreshEcon(); }});
        sNext.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ advanceRound(1); buzz(); refreshEcon(); }});
        stgRow.addView(sPrev); stgRow.addView(econStageTv); stgRow.addView(sNext);
        root.addView(stgRow);
        econEventTv=new TextView(this);
        econEventTv.setText(stgNow>0?nextTFTEvent(stgNow,rndNow):Loc.t("tap ▶ to set stage","▶를 탭해 스테이지 설정"));
        econEventTv.setTextColor(GOLD); econEventTv.setTextSize(12); econEventTv.setGravity(Gravity.CENTER); econEventTv.setPadding(0,4,0,4);
        root.addView(econEventTv);
        econTimelineTv=new TextView(this);
        String timelineStr=stgNow>0?buildStageSummary(stgNow,rndNow):"";
        econTimelineTv.setText(timelineStr);
        econTimelineTv.setTextColor(DIM); econTimelineTv.setTextSize(9); econTimelineTv.setGravity(Gravity.CENTER);
        econTimelineTv.setPadding(0,0,0,8);
        econTimelineTv.setVisibility(timelineStr.isEmpty()?View.GONE:View.VISIBLE);
        root.addView(econTimelineTv);

        // ◇ HEALTH — HP remaining this game
        int hpNow=pool.getHp();
        ui.addSecHdr(root, Loc.t("HEALTH","체력"), hpNow>50?GREEN:hpNow>20?GOLD:BLOODL);
        econHpTv=new TextView(this); econHpTv.setText(hpNow+" HP");
        econHpTv.setTextColor(hpNow>50?GREEN:hpNow>20?GOLD:BLOODL);
        econHpTv.setTextSize(ui.ts(24)); econHpTv.setTypeface(null,android.graphics.Typeface.BOLD);
        econHpTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hptl=new LinearLayout.LayoutParams(-1,-2); hptl.setMargins(0,4,0,0); econHpTv.setLayoutParams(hptl);
        root.addView(econHpTv);
        LinearLayout dmgRow=new LinearLayout(this);
        LinearLayout.LayoutParams drl=new LinearLayout.LayoutParams(-1,-2); drl.setMargins(0,6,0,0); dmgRow.setLayoutParams(drl);
        int[] dmgs={-5,-10,-20,5}; String[] dmgLbls={"-5","-10","-20","+5"};
        for(int i=0;i<4;i++){
            final int delta=dmgs[i];
            TextView db=new TextView(this); db.setText(dmgLbls[i]);
            db.setTextColor(delta<0?BLOODL:GREEN); db.setTextSize(12); db.setGravity(Gravity.CENTER); db.setPadding(0,9,0,9);
            db.setBackground(ui.box(CARD,6,delta<0?BLOODL:GREEN,1));
            LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(0,-2,1f); dl.setMargins(i>0?4:0,0,0,0); db.setLayoutParams(dl);
            db.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ pool.setHp(pool.getHp()+delta); buzz(); refreshEcon(); }});
            ui.pressFeedback(db); dmgRow.addView(db);
        }
        TextView fullBtn=new TextView(this); fullBtn.setText(Loc.t("FULL","가득"));
        fullBtn.setTextColor(GREEN); fullBtn.setTextSize(12); fullBtn.setGravity(Gravity.CENTER); fullBtn.setPadding(0,9,0,9);
        fullBtn.setBackground(ui.box(CARD,6,GREEN,1));
        LinearLayout.LayoutParams fbl=new LinearLayout.LayoutParams(0,-2,1f); fbl.setMargins(4,0,0,0); fullBtn.setLayoutParams(fbl);
        fullBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ pool.setHp(100); buzz(); refreshEcon(); }});
        ui.pressFeedback(fullBtn); dmgRow.addView(fullBtn);
        root.addView(dmgRow);
        econRoundsLeftTv=new TextView(this);
        econRoundsLeftTv.setTextSize(10); econRoundsLeftTv.setPadding(2,3,2,0);
        int stgForHp=pool.getStageNum();
        int[] stageDmg=SetData.STAGE_BASE_DMG;
        int hpDmg=stageDmg[Math.min(stgForHp,stageDmg.length-1)];
        if(hpNow>0 && hpDmg>0){
            int losses=hpNow/hpDmg;
            String lossText=losses<=2?Loc.t("~"+losses+" losses left before elim", "탈락까지 ~"+losses+"패 남음"):Loc.t("~"+losses+" losses left", "~"+losses+"패 남음");
            econRoundsLeftTv.setText(lossText);
            econRoundsLeftTv.setTextColor(losses<=2?BLOODL:losses<=5?GOLD:ASH);
            econRoundsLeftTv.setVisibility(View.VISIBLE);
        } else { econRoundsLeftTv.setVisibility(View.GONE); }
        root.addView(econRoundsLeftTv);
        econLossBtnTv=new TextView(this);
        econLossBtnTv.setGravity(Gravity.CENTER); econLossBtnTv.setPadding(0,9,0,9); econLossBtnTv.setTextSize(12);
        LinearLayout.LayoutParams lbpl=new LinearLayout.LayoutParams(-1,-2); lbpl.setMargins(0,6,0,0); econLossBtnTv.setLayoutParams(lbpl);
        if(stgForHp>0 && hpDmg>0){
            econLossBtnTv.setText(Loc.t("LOSS  −"+hpDmg+" HP  (stage "+stgForHp+" base)", "패배  −"+hpDmg+" HP  ("+stgForHp+"스테이지 기준)"));
            econLossBtnTv.setTextColor(Kit.WARN); econLossBtnTv.setBackground(ui.box(CARD,6,BLOODL,2));
            econLossBtnTv.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                armEconUndo(Loc.t("hp loss","체력 감소"));
                int st=pool.getStageNum(); int[] sd=SetData.STAGE_BASE_DMG;
                pool.setHp(pool.getHp()-sd[Math.min(st,sd.length-1)]); buzz(); refreshEcon();
            }});
            ui.pressFeedback(econLossBtnTv);
        } else {
            econLossBtnTv.setText(Loc.t("LOSS  (set stage first)","패배  (먼저 스테이지 설정)"));
            econLossBtnTv.setTextColor(DIM); econLossBtnTv.setBackground(ui.box(CARD,6,EDGE,1));
        }
        root.addView(econLossBtnTv);

        // ✦ LEVELING — gold to the next level, from the XP the scry read off the
        // level button (worst case if XP progress is unknown). 4g buys 4 XP.
        ui.addSecHdr(root, Loc.t("LEVELING","레벨링"), GOLD);
        LinearLayout lvCard=new LinearLayout(this); lvCard.setOrientation(LinearLayout.VERTICAL);
        lvCard.setBackground(ui.box(CARD,6,EDGE,1)); lvCard.setPadding(14,12,14,12);
        LinearLayout.LayoutParams lvl2=new LinearLayout.LayoutParams(-1,-2); lvl2.setMargins(0,4,0,0); lvCard.setLayoutParams(lvl2);
        int xpCur=pool.getXpCur(), xpNeed=pool.getXpNeed();
        int xpTable=Pool.xpToNext(level);
        // trust the scanned "need" only when it matches the current level's table row
        int into = (xpNeed==xpTable && xpCur>=0) ? xpCur : 0;
        if(level>=10 || xpTable<=0){
            TextView lt=new TextView(this); lt.setText(Loc.t("Level "+level+" — max", "레벨 "+level+" — 최대"));
            lt.setTextColor(BONE); lt.setTextSize(14); lt.setTypeface(null,android.graphics.Typeface.BOLD);
            lvCard.addView(lt);
        } else {
            int g=Pool.goldToNextLevel(level, into);
            TextView lt=new TextView(this);
            lt.setText("Lv "+level+" → "+(level+1)+":  "+g+"g");
            lt.setTextColor(GOLD); lt.setTextSize(18); lt.setTypeface(null,android.graphics.Typeface.BOLD);
            lvCard.addView(lt);
            TextView ld=new TextView(this);
            ld.setText(into>0
                ? Loc.t("xp "+into+"/"+xpTable+" (scryed)", "경험치 "+into+"/"+xpTable+" (스캔됨)")
                : Loc.t("xp 0/"+xpTable+" assumed — scry to read your real xp", "경험치 0/"+xpTable+" 가정 — 스캔하면 실제 값 표시"));
            ld.setTextColor(ASH); ld.setTextSize(10); lvCard.addView(ld);
            // roll-vs-level nudge using current gold
            TextView lr=new TextView(this);
            if(gold>=g+10) lr.setText(Loc.t("you can level AND keep "+(gold-g)+"g — leveling is cheap here", "레벨업하고 "+(gold-g)+"g도 남길 수 있습니다 — 지금 레벨업이 저렴"));
            else if(gold>=g) lr.setText(Loc.t("leveling now spends down to "+(gold-g)+"g", "레벨업 시 "+(gold-g)+"g까지 소모"));
            else lr.setText(Loc.t((g-gold)+"g short of the level-up", "레벨업까지 "+(g-gold)+"g 부족"));
            lr.setTextColor(DIM); lr.setTextSize(10); lr.setPadding(0,4,0,0); lvCard.addView(lr);
        }
        root.addView(lvCard);

        // ✦ STAGE FORECAST — last scryed round, what a loss costs, what's coming
        String stage=pool.getStageRound();
        if(!stage.isEmpty()){
            ui.addSecHdr(root, Loc.t("STAGE ","스테이지 ")+stage, GOLD);
            LinearLayout stCard=new LinearLayout(this); stCard.setOrientation(LinearLayout.VERTICAL);
            stCard.setBackground(ui.box(CARD,6,EDGE,1)); stCard.setPadding(14,12,14,12);
            LinearLayout.LayoutParams stl=new LinearLayout.LayoutParams(-1,-2); stl.setMargins(0,4,0,0); stCard.setLayoutParams(stl);
            int stg=0, rnd=0;
            try{ String[] sr=stage.split("-"); stg=Integer.parseInt(sr[0]); rnd=Integer.parseInt(sr[1]); }catch(Exception e){}
            int base=SetData.STAGE_BASE_DMG[Math.min(stg, SetData.STAGE_BASE_DMG.length-1)];
            TextView dmg=new TextView(this);
            dmg.setText(Loc.t("a loss costs ~"+base+" HP + 1 per surviving enemy unit", "패배 시 체력 ~"+base+" + 생존 적 유닛당 1"));
            dmg.setTextColor(BONE); dmg.setTextSize(12); stCard.addView(dmg);
            String coming;
            if(stg>=2 && stg<=4 && rnd==3)      coming=Loc.t("⛧ Realm of Gods NEXT round ("+stg+"-4) — know your pick", "⛧ 다음 라운드 신들의 영역 ("+stg+"-4) — 선택을 미리 확인");
            else if(stg>=2 && stg<=4 && rnd<3)  coming=Loc.t("Realm of Gods at "+stg+"-4 · PvE at "+stg+"-7", "신들의 영역 "+stg+"-4 · PvE "+stg+"-7");
            else if(rnd<7)                       coming=Loc.t("PvE round at "+stg+"-7", "PvE 라운드 "+stg+"-7");
            else                                 coming=Loc.t("new stage next round — base damage rises", "다음 라운드 새 스테이지 — 기본 피해 증가");
            TextView nx=new TextView(this); nx.setText(coming);
            nx.setTextColor(rnd==3&&stg<=4?GOLD:ASH); nx.setTextSize(11); nx.setPadding(0,4,0,0); stCard.addView(nx);
            if(rnd==5||rnd==6){
                TextView slamTv=new TextView(this);
                slamTv.setText(Loc.t("Slam items — "+(7-rnd)+"r before PvE", "아이템 장착 — PvE까지 "+(7-rnd)+"라운드"));
                slamTv.setTextColor(GOLD); slamTv.setTextSize(11); slamTv.setTypeface(null,android.graphics.Typeface.BOLD);
                slamTv.setPadding(0,4,0,0); stCard.addView(slamTv);
            }
            root.addView(stCard);
        }

        // reset econ button (resets only gold+streak, not pool)
        Button resetEcon=new Button(this); resetEcon.setText(Loc.t("RESET ECON","경제 초기화")); resetEcon.setAllCaps(false);
        resetEcon.setBackground(ui.box(CARD,6,BLOOD,2)); resetEcon.setTextColor(ASH); resetEcon.setTextSize(12);
        resetEcon.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            pool.setGold(0); pool.setStreak(0); refreshEcon();
        }});
        LinearLayout.LayoutParams rel=new LinearLayout.LayoutParams(-1,-2); rel.setMargins(0,16,0,0); resetEcon.setLayoutParams(rel);
        root.addView(resetEcon);
    }

    // snapshot everything a GOLD-tab round button can touch; running the action
    // restores that exact state (refreshEcon repaints purely from pool state)
    private void armEconUndo(String label){
        final int g=pool.getGold(), s=pool.getStreak(), w=pool.getWins(), l=pool.getLosses(), hp=pool.getHp();
        final String sr=pool.getStageRound();
        econUndoLabel=label;
        econUndoAction=new Runnable(){ public void run(){
            pool.setGold(g); pool.setStreak(s); pool.setWins(w); pool.setLosses(l);
            pool.setHp(hp); pool.setStageRound(sr);
        }};
    }

    private void refreshEconUndo(){
        if(econUndoChip==null) return;
        if(econUndoAction!=null){
            econUndoChip.setText(Loc.t("↶  undo ", "↶  실행 취소 ")+econUndoLabel);
            econUndoChip.setVisibility(View.VISIBLE);
        } else econUndoChip.setVisibility(View.GONE);
    }

    void refreshEcon(){
        refreshHud();
        refreshEconUndo();
        if(econGoldTv==null) return;
        int gold=pool.getGold(); int streak=pool.getStreak();
        int intr=Pool.interest(gold); int toNext=Pool.toNextBracket(gold);
        int sBonus=Pool.streakBonus(streak); int income=Pool.expectedIncome(gold,streak);
        econGoldTv.setText(gold+"g");
        econInterestTv.setText(Loc.t("+"+intr+"g per round", "+"+intr+"g / 라운드"));
        econBracketTv.setText(gold>=50?Loc.t("max interest (50g+)","최대 이자 (50g+)"):Loc.t("+"+toNext+"g to next bracket", "다음 구간까지 +"+toNext+"g"));
        econBracketTv.setTextColor(gold>=50?GOLD:toNext<=2?GOLD:ASH);
        if(econEfficiencyTv!=null){
            int eff=gold>=50?gold-50:gold%10;
            if(eff>0){ econEfficiencyTv.setText(gold>=50?Loc.t(eff+"g above cap — spend freely", "한도 초과 "+eff+"g — 자유롭게 쓰세요"):Loc.t(eff+"g overhead — safe to spend without losing bracket", "여유 "+eff+"g — 구간 유지하고 써도 됩니다")); econEfficiencyTv.setTextColor(GREEN); econEfficiencyTv.setVisibility(View.VISIBLE); }
            else { econEfficiencyTv.setVisibility(View.GONE); }
        }
        int[] brackets={10,20,30,40,50};
        for(int i=0;i<5;i++){
            int b=brackets[i]; boolean reached=gold>=b; boolean cur=(gold/10)*10==b||(b==50&&gold>=50);
            econLadderTvs[i].setTextColor(reached?GOLD:EDGE);
            econLadderTvs[i].setTypeface(null,cur?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
            econLadderTvs[i].setBackground(ui.box(reached?CARD:CARD,4,reached?GOLD:EDGE,reached?2:1));
        }
        econStreakTv.setText(streak==0?"—":Math.abs(streak)+(streak>0?"W":"L"));
        econStreakTv.setTextColor(streak>0?GREEN:(streak<0?BLOODL:ASH));
        econBonusTv.setText(streakHint(streak,sBonus));
        econBonusTv.setTextColor(sBonus>0?ASH:DIM); econBonusTv.setVisibility(View.VISIBLE);
        if(econRecordTv!=null){
            int rW=pool.getWins(), rL=pool.getLosses(), rT=rW+rL;
            if(rT>0){ econRecordTv.setText(Loc.t(rW+"W  "+rL+"L  this game  ("+Math.round(100f*rW/rT)+"% winrate)", "이번 게임 "+rW+"승 "+rL+"패  ("+Math.round(100f*rW/rT)+"% 승률)")); econRecordTv.setVisibility(View.VISIBLE); }
            else { econRecordTv.setVisibility(View.GONE); }
        }
        if(econStreakRoiTv!=null){
            int roi=Pool.totalStreakGold(streak);
            if(roi>0){ econStreakRoiTv.setText(Loc.t("earned "+roi+"g this streak", "이번 연속에서 "+roi+"g 획득")); econStreakRoiTv.setVisibility(View.VISIBLE); }
            else { econStreakRoiTv.setVisibility(View.GONE); }
        }
        econIncomeTv.setText(income+"g");
        econBreakTv.setText(Loc.t("5 base  +  "+intr+"g interest  +  "+sBonus+"g streak", "기본 5  +  이자 "+intr+"g  +  연속 "+sBonus+"g"));
        if(econProjectedTv!=null) econProjectedTv.setText(Loc.t("~"+(gold+income*2)+"g in 2r  ·  ~"+(gold+income*4)+"g in 4r", "2라운드 후 ~"+(gold+income*2)+"g  ·  4라운드 후 ~"+(gold+income*4)+"g"));
        if(econWonBtnTv!=null) econWonBtnTv.setText(Loc.t("✓  WON  +"+income+"g", "✓  승리  +"+income+"g"));
        if(econNextRoundBtn!=null) econNextRoundBtn.setText(Loc.t("→ NEXT ROUND  +"+income+"g", "→ 다음 라운드  +"+income+"g"));
        if(econRollBudgetTv!=null) econRollBudgetTv.setText(rollBudgetHint(gold));
        if(econHpTv!=null){
            int hp=pool.getHp();
            econHpTv.setText(hp+" HP");
            econHpTv.setTextColor(hp>50?GREEN:hp>20?GOLD:BLOODL);
            if(econRoundsLeftTv!=null){
                int stgForDmg=pool.getStageNum();
                int[] sdmg=SetData.STAGE_BASE_DMG;
                int dmgPer=sdmg[Math.min(stgForDmg,sdmg.length-1)];
                if(hp>0 && dmgPer>0){
                    int losses=hp/dmgPer;
                    String lt=losses<=2?Loc.t("~"+losses+" losses before elim", "탈락까지 ~"+losses+"패 남음"):Loc.t("~"+losses+" losses left", "~"+losses+"패 남음");
                    econRoundsLeftTv.setText(lt);
                    econRoundsLeftTv.setTextColor(losses<=2?BLOODL:losses<=5?GOLD:ASH);
                    econRoundsLeftTv.setVisibility(View.VISIBLE);
                } else { econRoundsLeftTv.setVisibility(View.GONE); }
            }
            if(econLossBtnTv!=null){
                int stgL=pool.getStageNum(); int[] sdL=SetData.STAGE_BASE_DMG;
                int dmgL=stgL>0?sdL[Math.min(stgL,sdL.length-1)]:0;
                if(stgL>0 && dmgL>0){
                    econLossBtnTv.setText(Loc.t("LOSS  −"+dmgL+" HP  (stage "+stgL+" base)", "패배  −"+dmgL+" HP  ("+stgL+"스테이지 기준)"));
                    econLossBtnTv.setTextColor(Kit.WARN); econLossBtnTv.setBackground(ui.box(CARD,6,BLOODL,2));
                } else {
                    econLossBtnTv.setText(Loc.t("LOSS  (set stage first)","패배  (먼저 스테이지 설정)"));
                    econLossBtnTv.setTextColor(DIM); econLossBtnTv.setBackground(ui.box(CARD,6,EDGE,1));
                }
            }
        }
        if(econStageTv!=null){
            int stg=pool.getStageNum(), rnd=pool.getRoundNum();
            econStageTv.setText(stg>0?stg+"-"+rnd:"?");
            if(econEventTv!=null){
                String evtTxt=stg>0?nextTFTEvent(stg,rnd):Loc.t("tap ▶ to set stage","▶를 탭해 스테이지 설정");
                if(evtTxt.contains("Carousel")){
                    int hp=pool.getHp();
                    evtTxt+=(hp<50?Loc.t("  ·  take a unit to stabilize","  ·  안정용 유닛 선택"):hp>=70?Loc.t("  ·  take a component","  ·  조합 재료 선택"):"");
                }
                econEventTv.setText(evtTxt);
            }
            if(econTimelineTv!=null){
                String tl=stg>0?buildStageSummary(stg,rnd):"";
                econTimelineTv.setText(tl);
                econTimelineTv.setVisibility(tl.isEmpty()?View.GONE:View.VISIBLE);
            }
        }
    }

    private static String streakHint(int streak, int sBonus){
        int abs=Math.abs(streak); boolean win=streak>0;
        if(sBonus>0){
            String dir=win?Loc.t("win","승"):Loc.t("loss","패");
            if(abs>=6) return Loc.t("+3g "+dir+" streak  —  MAX bonus, protect it", "+3g "+dir+" 연속  —  최대 보너스, 유지하세요");
            if(abs>=4) return Loc.t("+2g "+dir+" streak  —  strong, maintain", "+2g "+dir+" 연속  —  강함, 유지하세요");
            return Loc.t("+1g "+dir+" streak bonus  —  maintain", "+1g "+dir+" 연속 보너스  —  유지하세요");
        }
        if(abs==0) return Loc.t("no streak  —  2W or 2L activates +1g/round bonus", "연속 없음  —  2승 또는 2패면 +1g/라운드 보너스");
        return Loc.t((win?"one more win":"one more loss")+"  →  +1g streak bonus", (win?"한 번 더 승리":"한 번 더 패배")+"  →  +1g 연속 보너스");
    }

    private static String rollBudgetHint(int gold){
        if(gold>=50) return Loc.t("max interest locked  ·  safe to level or roll freely", "최대 이자 확보  ·  레벨업·리롤 자유롭게 가능");
        if(gold>=30) return Loc.t("roll budget: "+(gold-30)+"g  (save at 30g)", "리롤 예산: "+(gold-30)+"g  (30g는 남기기)");
        return Loc.t("below 30g  ·  build back before rolling", "30g 미만  ·  리롤 전에 골드를 모으세요");
    }

    private void advanceRound(int delta){
        int stg=pool.getStageNum(), rnd=pool.getRoundNum();
        if(stg==0){ pool.setStageRoundNums(1,1); return; }
        int[] maxR={0,4,7,7,7,5,3};
        rnd+=delta;
        int max=maxR[Math.min(stg,maxR.length-1)];
        if(rnd>max){ stg=Math.min(stg+1,maxR.length-1); rnd=1; }
        else if(rnd<1){ stg=Math.max(stg-1,1); rnd=maxR[Math.min(stg,maxR.length-1)]; }
        pool.setStageRoundNums(stg, rnd);
    }

    private static String nextTFTEvent(int stage, int round){
        int[][] augs={{2,1},{3,2},{4,2}};
        for(int i=0;i<augs.length;i++){
            int as=augs[i][0], ar=augs[i][1];
            if(stage<as||(stage==as&&round<=ar)){
                if(stage==as&&round==ar) return Loc.t("★ AUGMENT OFFER NOW ("+(i+1)+"/3)", "★ 지금 증강 선택 ("+(i+1)+"/3)");
                int diff=(as-stage)*7+(ar-round);
                return Loc.t("★ "+(i+1)+". augment in ~"+diff+" rounds  ("+as+"-"+ar+")", "★ "+(i+1)+"번째 증강까지 ~"+diff+"라운드  ("+as+"-"+ar+")");
            }
        }
        int[] maxR={0,4,7,7,7,5,3};
        if(stage>0&&stage<maxR.length){
            int max=maxR[stage];
            if(round>=max) return Loc.t("◉ Carousel next", "◉ 다음은 캐러셀");
        }
        return Loc.t("all augments past · late game", "모든 증강 지남 · 후반전");
    }

    // forward timeline of upcoming events from (stage,round) exclusive — up to 5 entries
    private static String buildStageSummary(int stage, int round){
        if(stage<=0) return "";
        // all game events in chronological order: {stage, round, 0=aug/1=carousel}
        int[][] events={{1,4,1},{2,1,0},{2,7,1},{3,2,0},{3,7,1},{4,2,0},{4,7,1},{5,5,1},{6,3,1}};
        StringBuilder sb=new StringBuilder();
        int count=0;
        for(int[] ev : events){
            int es=ev[0], er=ev[1], et=ev[2];
            if(es<stage||(es==stage&&er<=round)) continue;
            if(count>0) sb.append("  ·  ");
            sb.append(es).append("-").append(er).append(et==0?" ★":" ◉");
            count++;
            if(count>=5) break;
        }
        return sb.toString();
    }

    private TextView makeAdjBtn(String label, int bg, int fg){
        TextView tv=new TextView(this); tv.setText(label);
        tv.setTextColor(fg); tv.setTextSize(20); tv.setGravity(Gravity.CENTER);
        tv.setBackground(ui.box(bg,6,BLOOD,2)); tv.setPadding(0,18,0,18);
        tv.setLayoutParams(new LinearLayout.LayoutParams(120,-2));
        return tv;
    }

    // ---- live COACH: advice drawn from the last board scan ----
    private void buildGuide(LinearLayout root){
        if(SetData.GODS.length>0) buildGodTracker(root); // Realm of Gods only exists in sets that have gods
        ui.pickRow(root, Loc.ko()?new String[]{"다음 할 일","배치"}:new String[]{"Next move","Position"}, new int[]{0,1}, guideTab, 8,
            new Ui.PickSetter(){ public void pick(int v){ guideTab=v; showPanel(); }});
        if(guideTab==1) buildPosition(root); else buildCoach(root);
    }

    // Champion names on your board right now, from the most recent scan (auto scan
    // Stars are stripped.
    private java.util.List<String> currentBoardNames(){
        java.util.List<String> names=new java.util.ArrayList<>();
        if(!autoScanResults.isEmpty()){
            for(String e:autoScanResults) names.add(scanEntryName(e));
        }
        return names;
    }

    // COACH sub-tab: recommend a line from the scanned board + econ state.
    private void buildCoach(LinearLayout root){
        java.util.List<String> board=currentBoardNames();
        CompAdvisor.Rec rec=CompAdvisor.recommend(board);

        if(!rec.hasBoard){
            ui.addSecHdr(root, Loc.t("COACH", "코치"), GOLD);
            TextView t=new TextView(this);
            t.setText(Loc.t("Scan your board first — hold the sigil to Auto Scan (or use Board Scan in the POOL tab). Then come back here for a recommended line and your next move.", "먼저 보드를 스캔하세요 — 문양을 길게 눌러 자동 스캔(또는 풀 탭의 보드 스캔)을 실행하세요. 그 뒤 여기서 추천 덱과 다음 행동을 확인할 수 있습니다."));
            t.setTextColor(ASH); t.setTextSize(12); t.setPadding(2,2,2,8); root.addView(t);
            return;
        }

        // HP urgency: when low, stabilizing trumps all comp strategy
        int coachHp=pool.getHp();
        if(coachHp>0 && coachHp<40){
            TextView hpWarn=new TextView(this);
            boolean crit=coachHp<=20;
            hpWarn.setText(crit
                ? Loc.t("⚠ CRITICAL — "+coachHp+" HP.  2-star a unit, add frontline, or slam a full item NOW.  Win this round or you may die.", "⚠ 위험 — 체력 "+coachHp+".  지금 유닛 2성·전열 보강·완성 아이템 장착이 필요합니다.  이번 라운드를 이기지 못하면 탈락할 수 있습니다.")
                : Loc.t("⚠ Low HP ("+coachHp+").  Prioritize stabilizing before leveling or rolling for upgrades.  Find a 2-star first.", "⚠ 체력 낮음 ("+coachHp+").  레벨업·리롤보다 안정화가 먼저입니다.  먼저 2성을 만드세요."));
            hpWarn.setTextColor(crit?0xFF0A0800:VOID);
            hpWarn.setTextSize(12); hpWarn.setTypeface(null,android.graphics.Typeface.BOLD);
            hpWarn.setGravity(Gravity.CENTER); hpWarn.setBackground(ui.box(crit?BLOODL:GOLD,8,crit?BLOODL:GOLD,2));
            hpWarn.setPadding(12,12,12,12);
            LinearLayout.LayoutParams hwl=new LinearLayout.LayoutParams(-1,-2); hwl.setMargins(0,0,0,10); hpWarn.setLayoutParams(hwl);
            root.addView(hpWarn);
        }

        // ---- recommended line ----
        ui.addSecHdr(root, Loc.t("RECOMMENDED LINE", "추천 덱"), GOLD);
        if(!rec.comp.isEmpty()){
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(ui.box(CARD,8,GOLD,2)); card.setPadding(14,12,14,12);
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2); clp.setMargins(0,0,0,8); card.setLayoutParams(clp);

            LinearLayout top=new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
            TextView cn=new TextView(this); cn.setText(rec.comp);
            cn.setTextColor(BONE); cn.setTextSize(16); cn.setTypeface(null,android.graphics.Typeface.BOLD);
            cn.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
            top.addView(cn);
            if(!rec.tier.isEmpty()){
                TextView tb=new TextView(this); tb.setText(rec.tier);
                tb.setTextColor(VOID); tb.setTextSize(13); tb.setTypeface(null,android.graphics.Typeface.BOLD);
                tb.setGravity(Gravity.CENTER); tb.setBackground(ui.box(tierColor(rec.tier),5,tierColor(rec.tier),2));
                tb.setPadding(16,3,16,3); top.addView(tb);
            }
            card.addView(top);

            TextView carry=new TextView(this); carry.setText(Loc.t("Carry: ", "메인 캐리: ")+rec.carry);
            carry.setTextColor(GOLD); carry.setTextSize(13); carry.setPadding(0,6,0,0); card.addView(carry);
            int carryContest=pool.oppCount(rec.carry);
            if(carryContest>=2){
                TextView contWarn=new TextView(this);
                contWarn.setText(Loc.t("⚠ "+carryContest+" opponents on "+rec.carry+" — 3-star fast or consider pivoting.", "⚠ "+rec.carry+" 경합 "+carryContest+"명 — 빠르게 3성을 노리거나 전환을 고려하세요."));
                contWarn.setTextColor(Kit.WARN); contWarn.setTextSize(11); contWarn.setPadding(0,4,0,0); card.addView(contWarn);
            }

            int carryCost=Pool.costOf(rec.carry);
            if(carryCost==2||carryCost==3){
                int rollLv=carryCost==2?6:7;
                TextView rlv=new TextView(this);
                rlv.setText(Loc.t("Roll at Lv "+rollLv+" ("+carryCost+"-cost slow roll)", "Lv "+rollLv+"에서 리롤 ("+carryCost+"코스트 슬로우 롤)"));
                rlv.setTextColor(ASH); rlv.setTextSize(11); rlv.setPadding(0,3,0,0); card.addView(rlv);
            }

            TextView items=new TextView(this);
            items.setText(Loc.t("Items: ", "아이템: ")+android.text.TextUtils.join("  ·  ", rec.items));
            items.setTextColor(BONE); items.setTextSize(12); items.setPadding(0,3,0,0); card.addView(items);

            if(!rec.note.isEmpty()){
                TextView note=new TextView(this); note.setText(rec.note);
                note.setTextColor(ASH); note.setTextSize(11); note.setPadding(0,5,0,0); card.addView(note);
            }
            root.addView(card);

            if(!rec.alsoCarries.isEmpty()){
                TextView also=new TextView(this);
                also.setText(Loc.t("Other carries on your board: ", "보드의 다른 캐리: ")+android.text.TextUtils.join(", ", rec.alsoCarries));
                also.setTextColor(DIM); also.setTextSize(11); also.setPadding(2,0,2,8); root.addView(also);
            }
            // LOOK FOR: meta carries for this comp not yet on your board
            java.util.List<String> lookFor=new java.util.ArrayList<>();
            java.util.Set<String> boardSet=new java.util.HashSet<>(board);
            for(int lci=1;lci<SetData.CHAMPS.length;lci++){
                for(String lname:SetData.CHAMPS[lci]){
                    ChampItemData.Build lb=ChampItemData.get(lname);
                    if(lb==null||!rec.comp.equals(lb.comp)) continue;
                    if(!boardSet.contains(lname)) lookFor.add(lname);
                }
            }
            if(!lookFor.isEmpty()){
                TextView lfHdr=new TextView(this); lfHdr.setText(Loc.t("look for:", "찾을 유닛:"));
                lfHdr.setTextColor(ASH); lfHdr.setTextSize(10); lfHdr.setTypeface(null,android.graphics.Typeface.BOLD);
                lfHdr.setPadding(2,0,0,4); root.addView(lfHdr);
                LinearLayout lfRow=new LinearLayout(this); lfRow.setOrientation(LinearLayout.HORIZONTAL);
                lfRow.setPadding(0,0,0,8);
                for(String lname:lookFor){
                    int lco=Pool.costOf(lname);
                    TextView lchip=new TextView(this); lchip.setText(lname);
                    lchip.setTextColor(lco>0?COSTC[lco]:BONE); lchip.setTextSize(11); lchip.setGravity(Gravity.CENTER);
                    lchip.setBackground(ui.box(CARD,6,lco>0?COSTC[lco]:EDGE,1)); lchip.setPadding(10,6,10,6);
                    LinearLayout.LayoutParams lcl=new LinearLayout.LayoutParams(-2,-2); lcl.setMargins(0,0,6,0); lchip.setLayoutParams(lcl);
                    lfRow.addView(lchip);
                }
                root.addView(lfRow);
            }
        } else if(!ChampItemData.hasAny()){
            // no verified builds for this set yet: show nothing rather than a placeholder
        } else {
            TextView t=new TextView(this);
            t.setText(Loc.t("No marked meta carry on your board yet. Itemize your strongest, least-contested unit and look for a carry to commit to.", "보드에 아직 표시된 메타 캐리가 없습니다. 가장 강하고 경합이 적은 유닛에 아이템을 주고, 확정할 캐리를 찾아보세요."));
            t.setTextColor(ASH); t.setTextSize(12); t.setPadding(2,2,2,8); root.addView(t);
        }

        // unique board names, computed once and reused by BOARD ITEMS + YOUR UNITS
        java.util.LinkedHashSet<String> uniqueBoard=new java.util.LinkedHashSet<>(board);

        // ---- board items reference: all scanned board champs with known item builds ----
        java.util.LinkedHashMap<String,ChampItemData.Build> boardBuilds=new java.util.LinkedHashMap<>();
        for(String bn : uniqueBoard){
            ChampItemData.Build bb=ChampItemData.get(bn);
            if(bb!=null) boardBuilds.put(bn, bb);
        }
        if(!boardBuilds.isEmpty()){
            ui.addSecHdr(root, Loc.t("BOARD ITEMS", "보드 아이템"), GOLD);
            for(java.util.Map.Entry<String,ChampItemData.Build> be : boardBuilds.entrySet()){
                String bn=be.getKey(); ChampItemData.Build bb=be.getValue();
                int bco=Pool.costOf(bn);
                LinearLayout biRow=new LinearLayout(this); biRow.setOrientation(LinearLayout.HORIZONTAL); biRow.setGravity(Gravity.CENTER_VERTICAL);
                biRow.setBackground(ui.box(CARD,6,EDGE,1)); biRow.setPadding(10,7,10,7);
                LinearLayout.LayoutParams bil=new LinearLayout.LayoutParams(-1,-2); bil.setMargins(0,0,0,4); biRow.setLayoutParams(bil);
                TextView bnTv=new TextView(this); bnTv.setText(bn);
                bnTv.setTextColor(bco>0?COSTC[bco]:BONE); bnTv.setTextSize(12); bnTv.setTypeface(null,android.graphics.Typeface.BOLD);
                LinearLayout.LayoutParams bnl=new LinearLayout.LayoutParams(-2,-2); bnl.setMargins(0,0,8,0); bnTv.setLayoutParams(bnl);
                TextView biTv=new TextView(this); biTv.setText(android.text.TextUtils.join("  ·  ", bb.items));
                biTv.setTextColor(ASH); biTv.setTextSize(11); biTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
                biRow.addView(bnTv); biRow.addView(biTv); root.addView(biRow);
            }
        }

        // ---- your units (ranked + contested) ----
        ui.addSecHdr(root, Loc.t("YOUR UNITS", "내 유닛"), GOLD);
        int perRow=0; LinearLayout row=null;
        for(String name:uniqueBoard){
            if(perRow%3==0){ row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); root.addView(row); }
            String t=ChampItemData.tierOf(name);
            int contest=pool.oppCount(name);
            TextView chip=new TextView(this);
            String label=name+(t.isEmpty()?"":("  "+t))+(contest>0?("  ◉"+contest):"");
            chip.setText(label);
            chip.setTextColor(t.isEmpty()?ASH:tierColor(t)); chip.setTextSize(11); chip.setGravity(Gravity.CENTER);
            chip.setBackground(ui.box(CARD,6,t.isEmpty()?EDGE:tierColor(t),t.isEmpty()?1:2)); chip.setPadding(0,8,0,8);
            LinearLayout.LayoutParams chl=new LinearLayout.LayoutParams(0,-2,1f); chl.setMargins(2,2,2,2); chip.setLayoutParams(chl);
            row.addView(chip); perRow++;
        }
        // pad the last row so chips keep even widths
        while(perRow%3!=0){ TextView sp=new TextView(this); LinearLayout.LayoutParams spl=new LinearLayout.LayoutParams(0,-2,1f); spl.setMargins(2,2,2,2); sp.setLayoutParams(spl); row.addView(sp); perRow++; }

        TextView legend=new TextView(this);
        legend.setText(Loc.t("◉ = players contesting this unit (from your scans)", "◉ = 이 유닛을 경합하는 플레이어 수 (스캔 기준)"));
        legend.setTextColor(DIM); legend.setTextSize(10); legend.setPadding(2,4,2,8); root.addView(legend);

        // ---- next move (econ/tempo) ----
        ui.addSecHdr(root, Loc.t("NEXT MOVE", "다음 행동"), GOLD);
        TextView econ=new TextView(this);
        econ.setText(CompAdvisor.econCall(pool.getLevel(), pool.getGold(), pool.getStageRound()));
        econ.setTextColor(BONE); econ.setTextSize(12); econ.setPadding(2,2,2,6); root.addView(econ);

        String lvCurve = CompAdvisor.levelCurve(pool.getLevel(), pool.getStageRound());
        if(!lvCurve.isEmpty()){
            TextView lvc = new TextView(this);
            lvc.setText(lvCurve);
            int lvExp = CompAdvisor.expectedLevel(pool.getStageRound());
            int lvDiff = pool.getLevel() - lvExp;
            lvc.setTextColor(lvDiff >= 1 ? GREEN : lvDiff == 0 ? GOLD : BLOODL);
            lvc.setTextSize(12); lvc.setPadding(2,0,2,6); root.addView(lvc);
        }

        // roll-or-hold: real Monte-Carlo odds of hitting the recommended carry
        // rolling current gold at current level (same sim the ODDS tab uses), so
        // the coach answers "should I roll?" with a number instead of a platitude.
        if(!rec.carry.isEmpty()){
            int co=Pool.costOf(rec.carry);
            if(co>=1 && co<SetData.CHAMPS.length && co-1<ODDS[level].length){
                int rem=pool.remaining(rec.carry);
                int tier=0; for(String n:SetData.CHAMPS[co]) tier+=pool.remaining(n);
                tier=Math.max(0, tier-pool.getJunk(co));
                int lvl=pool.getLevel(); int rollGold=Math.min(60, pool.getGold());
                if(rem>0 && tier>0 && rollGold>=2 && lvl>=1 && lvl<=10){
                    double pHit=RollMath.hitChances(lvl, co, Math.min(rem,tier), tier, rollGold, 1)[0];
                    int pct=(int)Math.round(pHit*100);
                    String verdict = pHit>=0.7 ? Loc.t("ROLL — strong odds to hit.", "리롤 — 확률이 높습니다.")
                                   : pHit>=0.4 ? Loc.t("Roll only if you need the board now; otherwise bank.", "지금 보드가 꼭 필요할 때만 리롤, 아니면 골드 모으기.")
                                   :             Loc.t("HOLD — bank or level up, the odds are thin.", "홀드 — 골드를 모으거나 레벨업하세요. 확률이 낮습니다.");
                    TextView roll=new TextView(this);
                    roll.setText(Loc.t("Roll check: "+pct+"% to hit "+rec.carry+" with "+rollGold+"g at lv"+lvl+".  "+verdict, "리롤 확인: Lv"+lvl+", "+rollGold+"g로 "+rec.carry+" 약 "+pct+"% 확률.  ")+verdict);
                    roll.setTextColor(pHit>=0.7?GREEN:pHit>=0.4?GOLD:ASH); roll.setTextSize(12);
                    roll.setPadding(2,0,2,6); root.addView(roll);
                }
            }
        }

        TextView ctx=new TextView(this);
        String stage=pool.getStageRound();
        ctx.setText(Loc.t("lv ", "Lv ")+pool.getLevel()+"  ·  "+pool.getGold()+"g"+(stage.isEmpty()?"":("  ·  "+stage))
                +(ChampItemData.hasAny()?Loc.t("  ·  builds: patch ", "  ·  빌드: 패치 ")+ChampItemData.PATCH
                                        :""));
        ctx.setTextColor(DIM); ctx.setTextSize(10); ctx.setPadding(2,0,2,4); root.addView(ctx);
    }

    // POSITION sub-tab: where to stand. Sorts the scanned board front/back/flank
    // and lists the evergreen fundamentals (PositionAdvisor) — no per-patch upkeep, just the reliable half of positioning.
    private void buildPosition(LinearLayout root){
        java.util.List<String> board=currentBoardNames();
        PositionAdvisor.Plan p=PositionAdvisor.plan(board, pool.getStageRound());

        if(!p.hasBoard){
            ui.addSecHdr(root, Loc.t("POSITION", "배치"), GOLD);
            TextView t=new TextView(this);
            t.setText(Loc.t("Scan your board first — hold the sigil to Auto Scan (or use Board Scan in the POOL tab). Then come back here for a front/back placement map and the positioning checklist.", "먼저 보드를 스캔하세요 — 문양을 길게 눌러 자동 스캔(또는 풀 탭의 보드 스캔)을 실행하세요. 그 뒤 여기서 전열/후열 배치도와 배치 체크리스트를 볼 수 있습니다."));
            t.setTextColor(ASH); t.setTextSize(12); t.setPadding(2,2,2,8); root.addView(t);
            return;
        }

        // ---- carry corner callout ----
        if(!p.carry.isEmpty()){
            ui.addSecHdr(root, Loc.t("PROTECT YOUR CARRY", "캐리 보호"), GOLD);
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(ui.box(CARD,8,GOLD,2)); card.setPadding(14,12,14,12);
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2); clp.setMargins(0,0,0,8); card.setLayoutParams(clp);
            TextView cn=new TextView(this); cn.setText(p.carry+"  →  "+p.carryCorner);
            cn.setTextColor(BONE); cn.setTextSize(15); cn.setTypeface(null,android.graphics.Typeface.BOLD); card.addView(cn);
            TextView sub=new TextView(this); sub.setText(Loc.t("Back row, hugging the wall. Switch corners next round so it can't be pre-aimed.", "후열 벽 쪽 구석에 두세요. 다음 라운드에는 반대 구석으로 옮겨 저격을 피하세요."));
            sub.setTextColor(ASH); sub.setTextSize(11); sub.setPadding(0,5,0,0); card.addView(sub);
            root.addView(card);
        }

        // ---- front / back / flank lists ----
        if(!p.rolesKnown){
            // no verified front/back roles for this set yet: leave the map out
        } else {
            ui.addSecHdr(root, Loc.t("PLACEMENT MAP", "배치도"), GOLD);
            addPlaceRow(root, Loc.t("BACK", "후열"),  p.backline,  GOLD,  Loc.t("hypercarries + casters, far from melee", "하이퍼캐리 + 캐스터, 근접과 최대한 떨어뜨리기"));
            addPlaceRow(root, Loc.t("FRONT", "전열"), p.frontline, BLOODL,Loc.t("tanks + bruisers, soak the damage", "탱커 + 브루저, 피해 흡수"));
            if(!p.flankers.isEmpty())
                addPlaceRow(root, Loc.t("FLANK", "측면"), p.flankers, GREEN, Loc.t("divers — side/front corner toward their backline", "돌격형 — 상대 후열을 노리는 측면/앞 구석"));
        }

        // ---- fundamentals checklist ----
        ui.addSecHdr(root, Loc.t("FUNDAMENTALS", "배치 기본 원칙"), GOLD);
        for(String tip:p.tips){
            TextView tv=new TextView(this); tv.setText("•  "+tip);
            tv.setTextColor(BONE); tv.setTextSize(12); tv.setPadding(2,3,2,3); root.addView(tv);
        }

        TextView foot=new TextView(this);
        foot.setText(Loc.t("Positioning is meta-stable — these rules hold across patches.", "배치 원칙은 메타와 무관하게 패치가 바뀌어도 유지됩니다."));
        foot.setTextColor(DIM); foot.setTextSize(10); foot.setPadding(2,8,2,4); root.addView(foot);
    }

    // One labelled placement row: a colored zone tag + the units that go there.
    private void addPlaceRow(LinearLayout root, String label, java.util.List<String> units, int color, String hint){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2); rlp.setMargins(0,2,0,2); row.setLayoutParams(rlp);
        TextView tag=new TextView(this); tag.setText(label); tag.setGravity(Gravity.CENTER);
        tag.setTextColor(VOID); tag.setTextSize(11); tag.setTypeface(null,android.graphics.Typeface.BOLD);
        tag.setBackground(ui.box(color,5,color,2)); tag.setPadding(0,6,0,6);
        LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-2,0.28f); tl.setMargins(0,0,8,0); tag.setLayoutParams(tl);
        row.addView(tag);
        TextView names=new TextView(this);
        names.setText(units.isEmpty()?"—":android.text.TextUtils.join(", ", units));
        names.setTextColor(units.isEmpty()?DIM:BONE); names.setTextSize(12);
        names.setLayoutParams(new LinearLayout.LayoutParams(0,-2,0.72f)); row.addView(names);
        root.addView(row);
        TextView h=new TextView(this); h.setText(hint);
        h.setTextColor(ASH); h.setTextSize(10); h.setPadding(2,0,2,4); root.addView(h);
    }

    // ⛧ REALM OF GODS tracker (Set 17 mechanic). Two gods appear per game in the
    // Realm (replaces carousels at 2-4 / 3-4 / 4-4); favoring one with 2+ offering
    // picks earns their Boon armory at 4-7. Track your two gods and your picks.
    private void buildGodTracker(LinearLayout root){
        ui.addSecHdr(root, Loc.t("⛧ REALM OF GODS", "⛧ 신들의 영역"), GOLD);
        for(int slot=1;slot<=2;slot++){
            final int fs=slot;
            String god=pool.getGod(slot);
            if(godPickSlot==slot){
                // picker open for this slot: 9 god chips in 3 rows
                TextView pk=new TextView(this); pk.setText(Loc.t("choose god "+(slot==1?"I":"II")+":", "신 선택 "+(slot==1?"I":"II")+":"));
                pk.setTextColor(ASH); pk.setTextSize(10); pk.setPadding(2,2,2,2); root.addView(pk);
                LinearLayout grow=null;
                for(int g=0;g<SetData.GODS.length;g++){
                    if(g%3==0){ grow=new LinearLayout(this); root.addView(grow); }
                    final String gn=SetData.GODS[g];
                    TextView gc=new TextView(this); gc.setText(gn);
                    gc.setTextColor(BONE); gc.setTextSize(11); gc.setGravity(Gravity.CENTER);
                    gc.setBackground(ui.box(CARD,6,EDGE,1)); gc.setPadding(0,10,0,10);
                    LinearLayout.LayoutParams gcl=new LinearLayout.LayoutParams(0,-2,1f); gcl.setMargins(2,2,2,2); gc.setLayoutParams(gcl);
                    ui.pressFeedback(gc);
                    gc.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                        pool.setGod(fs, gn); godPickSlot=0; buzz(); showPanel();
                    }});
                    grow.addView(gc);
                }
            } else {
                LinearLayout gr=new LinearLayout(this); gr.setOrientation(LinearLayout.HORIZONTAL);
                gr.setGravity(Gravity.CENTER_VERTICAL);
                gr.setBackground(ui.box(CARD,6,god.isEmpty()?EDGE:GOLD,god.isEmpty()?1:2)); gr.setPadding(10,8,10,8);
                LinearLayout.LayoutParams grl=new LinearLayout.LayoutParams(-1,-2); grl.setMargins(0,0,0,4); gr.setLayoutParams(grl);
                TextView gl=new TextView(this);
                gl.setText(god.isEmpty()?(Loc.t("god ","신 ")+(slot==1?"I":"II")+Loc.t(": tap to set", ": 탭해서 설정")):god);
                gl.setTextColor(god.isEmpty()?ASH:BONE); gl.setTextSize(12);
                gl.setTypeface(null, god.isEmpty()?android.graphics.Typeface.NORMAL:android.graphics.Typeface.BOLD);
                gl.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
                gl.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                    godPickSlot=fs; showPanel();
                }});
                gr.addView(gl);
                if(!god.isEmpty()){
                    int picks=pool.getGodPicks(slot);
                    TextView pc=new TextView(this);
                    StringBuilder ps=new StringBuilder(Loc.t("picks ", "선택 "));
                    for(int i=0;i<3;i++) ps.append(i<picks?"⛧":"·");
                    pc.setText(ps.toString());
                    pc.setTextColor(picks>=2?GOLD:ASH); pc.setTextSize(12);
                    pc.setPadding(8,4,8,4);
                    pc.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                        pool.setGodPicks(fs, pool.getGodPicks(fs)+1); buzz(); showPanel();
                    }});
                    pc.setOnLongClickListener(new View.OnLongClickListener(){ public boolean onLongClick(View v){
                        pool.setGodPicks(fs, pool.getGodPicks(fs)-1); buzz(); showPanel(); return true;
                    }});
                    gr.addView(pc);
                    TextView gx=new TextView(this); gx.setText("✕");
                    gx.setTextColor(ASH); gx.setTextSize(12); gx.setPadding(10,4,4,4);
                    gx.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                        pool.setGod(fs,""); pool.setGodPicks(fs,0); showPanel();
                    }});
                    gr.addView(gx);
                }
                root.addView(gr);
            }
        }
        int p1=pool.getGodPicks(1), p2=pool.getGodPicks(2);
        TextView boon=new TextView(this);
        if(p1>=2 || p2>=2){
            String favored=p1>=p2?pool.getGod(1):pool.getGod(2);
            boon.setText(Loc.t("✦ "+favored+" is favored — Boon armory comes at 4-7", "✦ "+favored+" 우세 — 4-7에 축복 무기고 등장"));
            boon.setTextColor(GOLD);
        } else {
            boon.setText(Loc.t("offerings at 2-4 / 3-4 / 4-4 · favor one god 2+ times for their Boon at 4-7", "제물 2-4 / 3-4 / 4-4 · 한 신을 2회 이상 고르면 4-7에 축복 등장"));
            boon.setTextColor(DIM);
        }
        boon.setTextSize(9); boon.setPadding(2,2,2,10);
        root.addView(boon);
    }

    // Used by scan buttons when accessibility is unavailable: tell the user the
    // exact problem — not enabled at all, or enabled in settings but not running.
    // Jump straight to TFT Scryer's own accessibility page when the OS supports
    // it (Android 12+), so a stuck toggle is one OFF/ON away instead of hidden
    // in the full service list. Falls back to the list if the deep link fails.
    private void openAccessibilitySettings(){
        if(Build.VERSION.SDK_INT >= 31){
            try{
                Intent i=new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS");
                android.content.ComponentName cn=new android.content.ComponentName(
                        this, TFTAccessibilityService.class);
                android.os.Bundle args=new android.os.Bundle();
                args.putString(":settings:fragment_args_key", cn.flattenToString());
                i.putExtra(":settings:fragment_args_key", cn.flattenToString());
                i.putExtra(":settings:show_fragment_args", args);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            }catch(Exception ignored){}
        }
        try{ Intent i=new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }catch(Exception e){}
    }

    private String accErrorMsg(){
        return TFTAccessibilityService.enabledInSettings(this)
            ? Loc.t("Accessibility is stuck: toggle TFT Scryer OFF then ON in Accessibility settings", "접근성이 멈춤: 접근성 설정에서 TFT Scryer를 껐다가 다시 켜 주세요")
            : Loc.t("Enable Accessibility service first", "먼저 접근성 서비스를 켜 주세요");
    }

    private void buildSettings(LinearLayout root){
        boolean accEnabled = Build.VERSION.SDK_INT >= 31 && TFTAccessibilityService.instance != null;
        // ON in Android settings but service not bound = stuck (common after updates)
        boolean accStuck = !accEnabled && Build.VERSION.SDK_INT >= 31
                && TFTAccessibilityService.enabledInSettings(this);

        // ◇ PERMISSIONS
        ui.addSecHdr(root, Loc.t("PERMISSIONS", "권한"), GOLD);

        LinearLayout accCard=new LinearLayout(this); accCard.setOrientation(LinearLayout.VERTICAL);
        accCard.setBackground(ui.box(CARD,6,accEnabled?GREEN:EDGE,accEnabled?2:1)); accCard.setPadding(12,10,12,10);
        LinearLayout.LayoutParams acardl=new LinearLayout.LayoutParams(-1,-2); acardl.setMargins(0,0,0,8); accCard.setLayoutParams(acardl);
        TextView accLabel=new TextView(this); accLabel.setText(Loc.t("Accessibility (silent scan)", "접근성 (조용한 스캔)"));
        accLabel.setTextColor(ASH); accLabel.setTextSize(10); accLabel.setLetterSpacing(0.05f); accCard.addView(accLabel);
        TextView accStatus=new TextView(this);
        accStatus.setText(accEnabled ? Loc.t("Enabled — scan works silently, no app switch", "켜짐 — 앱 전환 없이 조용히 스캔")
                : accStuck ? Loc.t("Stuck — switch shows ON but the service is not running", "멈춤 — 스위치는 켜짐이지만 서비스가 실행 중이 아님")
                : Loc.t("Disabled — scan buttons will not work", "꺼짐 — 스캔 버튼이 작동하지 않음"));
        accStatus.setTextColor(accEnabled?GREEN:BLOODL);
        accStatus.setTextSize(13); accStatus.setTypeface(null,android.graphics.Typeface.BOLD); accCard.addView(accStatus);
        if(!accEnabled){
            String steps;
            if(accStuck){
                steps = Loc.t("Android did not restart the service (happens after updates).\n"
                      + "Accessibility → TFT Scryer → toggle OFF, then ON again",
                      "Android가 서비스를 다시 시작하지 않았습니다 (업데이트 후 흔함).\n"
                      + "접근성 → TFT Scryer → 껐다가 다시 켜기");
            } else {
                steps = Build.VERSION.SDK_INT >= 33
                    ? Loc.t("1. App settings below → Allow restricted settings\n2. Accessibility → TFT Scryer → On",
                            "1. 아래 앱 설정 → 제한된 설정 허용\n2. 접근성 → TFT Scryer → 켜기")
                    : Loc.t("Accessibility → TFT Scryer → On", "접근성 → TFT Scryer → 켜기");
            }
            TextView accInstr=new TextView(this); accInstr.setText(steps);
            accInstr.setTextColor(ASH); accInstr.setTextSize(11); accInstr.setPadding(0,4,0,0); accCard.addView(accInstr);
        }
        root.addView(accCard);

        if(!accEnabled){
            LinearLayout accBtnRow=new LinearLayout(this); accBtnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams abrp=new LinearLayout.LayoutParams(-1,-2); abrp.setMargins(0,0,0,12); accBtnRow.setLayoutParams(abrp);
            // restricted-settings step only applies to a first-time enable, not a stuck toggle
            if(Build.VERSION.SDK_INT >= 33 && !accStuck){
                TextView appInfoBtn=new TextView(this); appInfoBtn.setText(Loc.t("App settings", "앱 설정"));
                appInfoBtn.setTextColor(BONE); appInfoBtn.setTextSize(12); appInfoBtn.setGravity(Gravity.CENTER);
                appInfoBtn.setPadding(0,10,0,10); appInfoBtn.setBackground(ui.box(CARD,6,EDGE,1));
                LinearLayout.LayoutParams aibl=new LinearLayout.LayoutParams(0,-2,1f); aibl.setMargins(0,0,4,0); appInfoBtn.setLayoutParams(aibl);
                appInfoBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                    try{ Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        i.setData(android.net.Uri.parse("package:"+getPackageName()));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }catch(Exception e){}
                }});
                accBtnRow.addView(appInfoBtn);
            }
            TextView accBtn=new TextView(this); accBtn.setText(Loc.t("Accessibility settings", "접근성 설정"));
            accBtn.setTextColor(BONE); accBtn.setTextSize(12); accBtn.setGravity(Gravity.CENTER);
            accBtn.setPadding(0,10,0,10); accBtn.setBackground(ui.box(CARD,6,EDGE,1));
            LinearLayout.LayoutParams abl=new LinearLayout.LayoutParams(0,-2,1f); accBtn.setLayoutParams(abl);
            accBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                openAccessibilitySettings();
            }});
            accBtnRow.addView(accBtn);
            root.addView(accBtnRow);
        }

        // ◇ SCAN
        ui.addSecHdr(root, Loc.t("SCAN", "스캔"), GOLD);

        scanStatusTv=new TextView(this);
        scanStatusTv.setText(lastScanStatus.isEmpty()?Loc.t("tap Scan to auto-fill gold, level & augments", "스캔을 탭하면 골드·레벨·증강이 자동 입력됩니다"):lastScanStatus);
        scanStatusTv.setTextColor(lastScanStatus.startsWith("✓")?GREEN:(lastScanStatus.startsWith("✗")?BLOODL:ASH));
        scanStatusTv.setTextSize(11); scanStatusTv.setPadding(2,0,0,8); root.addView(scanStatusTv);

        TextView scanBtn=new TextView(this); scanBtn.setText(Loc.t("Scan now", "지금 스캔"));
        scanBtn.setTextColor(BONE); scanBtn.setTextSize(13); scanBtn.setGravity(Gravity.CENTER);
        scanBtn.setPadding(0,12,0,12); scanBtn.setBackground(ui.box(BLOOD,6,BLOODL,2));
        LinearLayout.LayoutParams sbl=new LinearLayout.LayoutParams(-1,-2); sbl.setMargins(0,0,0,4); scanBtn.setLayoutParams(sbl);
        scanBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ triggerScan(); }});
        root.addView(scanBtn);

        TextView scanHint=new TextView(this);
        scanHint.setText(Loc.t("Reads gold, level & augments from TFT. Enable Accessibility above for silent scan with no app switch.", "TFT 화면에서 골드·레벨·증강을 읽습니다. 앱 전환 없는 조용한 스캔은 위 접근성을 켜 주세요."));
        scanHint.setTextColor(DIM); scanHint.setTextSize(10); scanHint.setPadding(2,4,0,0); root.addView(scanHint);

        // ◇ DEBUG LOG
        LinearLayout logHdrRow=new LinearLayout(this); logHdrRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lhrp=new LinearLayout.LayoutParams(-1,-2); lhrp.setMargins(0,14,0,4); logHdrRow.setLayoutParams(lhrp);
        TextView logHdr=new TextView(this); logHdr.setText(Loc.t("◇ DEBUG LOG", "◇ 디버그 로그"));
        logHdr.setTextColor(GOLD); logHdr.setTextSize(11); logHdr.setTypeface(null,android.graphics.Typeface.BOLD);
        logHdr.setLetterSpacing(0.1f); logHdr.setPadding(2,0,0,0);
        LinearLayout.LayoutParams lhtp=new LinearLayout.LayoutParams(0,-2,1f); logHdr.setLayoutParams(lhtp);
        logHdrRow.addView(logHdr);
        TextView copyLogBtn=new TextView(this); copyLogBtn.setText(Loc.t("⎘ copy", "⎘ 복사"));
        copyLogBtn.setTextColor(ASH); copyLogBtn.setTextSize(10); copyLogBtn.setGravity(Gravity.CENTER);
        copyLogBtn.setBackground(ui.box(CARD,5,EDGE,1)); copyLogBtn.setPadding(18,7,18,7);
        LinearLayout.LayoutParams cplp=new LinearLayout.LayoutParams(-2,-2); cplp.setMargins(0,0,6,0); copyLogBtn.setLayoutParams(cplp);
        ui.pressFeedback(copyLogBtn);
        copyLogBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            StringBuilder sb=new StringBuilder();
            synchronized(scanLog){ for(String l:scanLog) sb.append(l).append("\n"); }
            android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("tft-scan-log",sb.toString()));
            Toast.makeText(OverlayService.this,Loc.t("Log copied to clipboard","로그가 클립보드에 복사됨"),Toast.LENGTH_SHORT).show();
        }});
        logHdrRow.addView(copyLogBtn);
        TextView clearLogBtn=new TextView(this); clearLogBtn.setText(Loc.t("✕ clear", "✕ 지우기"));
        clearLogBtn.setTextColor(ASH); clearLogBtn.setTextSize(10); clearLogBtn.setGravity(Gravity.CENTER);
        clearLogBtn.setBackground(ui.box(CARD,5,EDGE,1)); clearLogBtn.setPadding(18,7,18,7);
        ui.pressFeedback(clearLogBtn);
        clearLogBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            clearScanLog(); mode=4; showPanel();
        }});
        logHdrRow.addView(clearLogBtn);
        root.addView(logHdrRow);

        // Debug scan: takes a popup screenshot and dumps every OCR block to the log
        // with its height and coordinates so you can diagnose detection failures.
        boolean canDbgScan = Build.VERSION.SDK_INT >= 31 && TFTAccessibilityService.instance != null;
        TextView dbgScanBtn=new TextView(this); dbgScanBtn.setText(Loc.t("Debug scan (dump all OCR blocks)", "디버그 스캔 (OCR 블록 전체 출력)"));
        dbgScanBtn.setTextColor(canDbgScan?BONE:ASH); dbgScanBtn.setTextSize(11); dbgScanBtn.setGravity(Gravity.CENTER);
        dbgScanBtn.setPadding(0,10,0,10); dbgScanBtn.setBackground(ui.box(CARD,6,canDbgScan?EDGE:DIM,1));
        LinearLayout.LayoutParams dbgl=new LinearLayout.LayoutParams(-1,-2); dbgl.setMargins(0,6,0,4); dbgScanBtn.setLayoutParams(dbgl);
        dbgScanBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if(!canDbgScan){ Toast.makeText(OverlayService.this,accErrorMsg(),Toast.LENGTH_LONG).show(); return; }
            clearScanLog();
            addScanLog("=== DEBUG SCAN ===");
            debugScanPending=true;
            closePanel(); // close so TFT is visible when screenshot runs
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){ public void run(){
                triggerPopupScan();
            }}, 350);
        }});
        root.addView(dbgScanBtn);

        LinearLayout logBox=new LinearLayout(this); logBox.setOrientation(LinearLayout.VERTICAL);
        logBox.setBackground(ui.box(CARD,4,EDGE,1)); logBox.setPadding(10,8,10,8);
        LinearLayout.LayoutParams lbp=new LinearLayout.LayoutParams(-1,-2); lbp.setMargins(0,0,0,0); logBox.setLayoutParams(lbp);
        synchronized(scanLog){
            if(scanLog.isEmpty()){
                TextView empty=new TextView(this); empty.setText(Loc.t("no scan log yet — tap Scan Now", "스캔 로그 없음 — ‘지금 스캔’을 탭하세요"));
                empty.setTextColor(DIM); empty.setTextSize(10); logBox.addView(empty);
            } else {
                for(String line : scanLog){
                    TextView lt=new TextView(this); lt.setText(line);
                    lt.setTextColor(line.startsWith("ERR")?BLOODL:ASH);
                    lt.setTextSize(9); lt.setPadding(0,1,0,1);
                    logBox.addView(lt);
                }
            }
        }
        root.addView(logBox);

        // ---- everything below is optional tuning: hidden until asked for, so a
        // first-time user sees one screen (enable accessibility → test a scan)
        // instead of seventeen sections of dials.
        TextView advBtn=new TextView(this);
        advBtn.setText(setupAdvanced?Loc.t("▾  HIDE ADVANCED SETTINGS","▾  고급 설정 숨기기"):Loc.t("▸  ADVANCED SETTINGS & CALIBRATION","▸  고급 설정 및 캘리브레이션"));
        advBtn.setTextColor(BONE); advBtn.setTextSize(13); advBtn.setGravity(Gravity.CENTER);
        advBtn.setTypeface(null,android.graphics.Typeface.BOLD);
        advBtn.setPadding(0,13,0,13); advBtn.setBackground(ui.box(CARD,6,setupAdvanced?GOLD:EDGE,setupAdvanced?2:1));
        LinearLayout.LayoutParams advl=new LinearLayout.LayoutParams(-1,-2); advl.setMargins(0,16,0,4); advBtn.setLayoutParams(advl);
        advBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            setupAdvanced=!setupAdvanced; showPanel();
        }});
        ui.pressFeedback(advBtn);
        root.addView(advBtn);
        if(!setupAdvanced){
            TextView advHint=new TextView(this);
            advHint.setText(Loc.t("Scanning already works with the defaults. In here: looks, behavior, automation calibration, and debug tools.", "기본값만으로 스캔이 작동합니다. 여기에는 화면·동작·자동화 캘리브레이션·디버그 도구가 있습니다."));
            advHint.setTextColor(DIM); advHint.setTextSize(10); advHint.setPadding(2,2,2,8);
            root.addView(advHint);
            return;
        }

        // ◇ TEMPLATES
        // ◇ GAME MODE — same shared champion pool in every PvP mode; the advice
        // panels adapt (Hyper Roll has no interest/streak econ, Tocker's is PvE)
        ui.addSecHdr(root, Loc.t("GAME MODE", "게임 모드"), GOLD);
        ui.pickRow(root, Loc.ko()?new String[]{"스탠다드","하이퍼 롤","더블 업","토커스","이벤트"}:GAME_MODES, new int[]{0,1,2,3,4}, pool.getGameMode(), 9,
            new Ui.PickSetter(){ public void pick(int v){
                if(v==4 && !SetData.eventAvailable()){
                    Toast.makeText(OverlayService.this,
                        Loc.t("No event-pool data yet — it arrives automatically via data sync once the event roster is published", "아직 이벤트 풀 데이터가 없습니다 — 이벤트 로스터가 공개되면 데이터 동기화로 자동 반영됩니다"),
                        Toast.LENGTH_LONG).show();
                    return;
                }
                pool.setGameMode(v);
                if(SetData.isEventActive()!=(v==4)){
                    SetData.applyEventRoster(v==4);
                    // learned sprites were reset with the roster — reload them for the new pool
                    new Thread(new Runnable(){ public void run(){ ChampionTemplates.load(OverlayService.this); }}).start();
                }
                buzz(); showPanel();
            }});
        TextView gmHint=new TextView(this);
        gmHint.setText(Loc.t("adjusts the econ & pool advice to the mode you queue — EVENT swaps to the event queue's own champion pool when its roster is published", "선택한 게임 모드에 맞게 경제·풀 조언을 조정합니다 — 이벤트는 로스터가 공개되면 전용 챔피언 풀로 바뀝니다"));
        gmHint.setTextColor(DIM); gmHint.setTextSize(10); gmHint.setPadding(2,0,2,8); root.addView(gmHint);

        // ◇ MORE SETTINGS — the long tail of tweakables folds away so first-time
        // SETUP is just permissions + scan + calibration
        final TextView moreTv=new TextView(this);
        moreTv.setText(setupShowAll?Loc.t("▾ MORE SETTINGS — tap to hide","▾ 더 많은 설정 — 탭해서 숨기기")
                :Loc.t("▸ MORE SETTINGS — display, HUD, automation, templates…","▸ 더 많은 설정 — 화면, HUD, 자동화, 템플릿…"));
        moreTv.setTextColor(setupShowAll?BONE:ASH); moreTv.setTextSize(ui.ts(11));
        moreTv.setTypeface(null,android.graphics.Typeface.BOLD);
        moreTv.setPadding(14,12,14,12);
        moreTv.setBackground(ui.box(CARD,6,EDGE,1));
        LinearLayout.LayoutParams morelp=new LinearLayout.LayoutParams(-1,-2);
        morelp.setMargins(0,10,0,6); moreTv.setLayoutParams(morelp);
        moreTv.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            setupShowAll=!setupShowAll; showPanel();
        }});
        root.addView(moreTv);
        final LinearLayout setupOuter=root;
        final LinearLayout advBox=new LinearLayout(this); advBox.setOrientation(LinearLayout.VERTICAL);
        advBox.setVisibility(setupShowAll?View.VISIBLE:View.GONE);
        root.addView(advBox);
        root=advBox;   // sections below the fold add themselves in here

        ui.addSecHdr(root, Loc.t("TEMPLATES", "템플릿"), GOLD);
        int tplCount=ChampionTemplates.boardTemplateCount();
        TextView tplCountTv=new TextView(this);
        tplCountTv.setText(tplCount==0
            ?Loc.t("No champion sprites learned yet (they're learned automatically during scans)","아직 학습된 챔피언 스프라이트가 없습니다 (스캔 중 자동 학습)")
            :Loc.t(tplCount+" champion sprite"+(tplCount==1?"":"s")+" learned (used to recognise units without tapping)", "챔피언 스프라이트 "+tplCount+"개 학습됨 (탭 없이 유닛 인식에 사용)"));
        tplCountTv.setTextColor(tplCount>0?ASH:DIM); tplCountTv.setTextSize(11); tplCountTv.setPadding(2,0,0,6);
        root.addView(tplCountTv);
        if(tplCount>0){
            TextView clearTpl=new TextView(this); clearTpl.setText(Loc.t("Forget learned sprites", "학습한 스프라이트 삭제"));
            clearTpl.setTextColor(BONE); clearTpl.setTextSize(12); clearTpl.setGravity(Gravity.CENTER);
            clearTpl.setPadding(0,10,0,10); clearTpl.setBackground(ui.box(CARD,6,BLOOD,2));
            LinearLayout.LayoutParams ctll=new LinearLayout.LayoutParams(-1,-2); ctll.setMargins(0,0,0,6); clearTpl.setLayoutParams(ctll);
            clearTpl.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                ChampionTemplates.clearAll(OverlayService.this); mode=4; showPanel();
            }});
            root.addView(clearTpl);
        }

        ui.addSecHdr(root, Loc.t("IN-GAME HUD", "인게임 HUD"), GOLD);

        TextView hudHint=new TextView(this);
        hudHint.setText(Loc.t("Drag the GOLD pill (tracked gold + projected income) above your gold counter; drag the XP pill above the level button. With AUTO GOLD & XP on, accuracy depends on the GOLD pill position — place it directly above your counter.", "골드 알약(추적 골드 + 예상 수입)을 게임 골드 카운터 위로, 경험치 알약을 레벨 버튼 위로 끌어다 놓으세요. 자동 골드·XP를 켜면 정확도는 골드 알약 위치에 달려 있습니다 — 카운터 바로 위에 두세요."));
        hudHint.setTextColor(DIM); hudHint.setTextSize(10); hudHint.setPadding(2,0,0,8); root.addView(hudHint);

        ui.pickRow(root, Loc.ko()?new String[]{"켜짐","꺼짐"}:new String[]{"ON","OFF"}, new int[]{1,0}, pool.getHudEnabled()?1:0, 14,
            new Ui.PickSetter(){ public void pick(int v){ pool.setHudEnabled(v==1); if(v==1) addHud(); else removeHud(); showPanel(); }});

        ui.addSecHdr(root, Loc.t("AUTO GOLD & XP", "자동 골드·XP"), GOLD);

        TextView gwHint=new TextView(this);
        gwHint.setText(Loc.t("Reads gold and XP in the background every few seconds. Position the GOLD pill right above your counter for an accurate read. Pauses during scans and hunts. Needs the accessibility service.", "몇 초마다 백그라운드에서 골드와 XP를 읽습니다. 정확히 읽으려면 골드 알약을 카운터 바로 위에 두세요. 스캔·사냥 중에는 멈춥니다. 접근성 서비스가 필요합니다."));
        gwHint.setTextColor(DIM); gwHint.setTextSize(10); gwHint.setPadding(2,0,0,8); root.addView(gwHint);

        boolean curGw=pool.getGoldWatch();
        LinearLayout gwRow=new LinearLayout(this); gwRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams gwRowLp=new LinearLayout.LayoutParams(-1,-2); gwRowLp.setMargins(0,0,0,14); gwRow.setLayoutParams(gwRowLp);
        String[] gwLabels=Loc.ko()?new String[]{"켜짐","꺼짐"}:new String[]{"ON","OFF"}; boolean[] gwVals={true,false};
        for(int i=0;i<2;i++){
            final boolean gv=gwVals[i];
            TextView btn=new TextView(this); btn.setText(gwLabels[i]);
            btn.setTextColor(BONE); btn.setTextSize(12); btn.setGravity(Gravity.CENTER);
            btn.setPadding(0,10,0,10);
            boolean sel=(curGw==gv);
            btn.setBackground(ui.box(sel?BLOOD:CARD,6,sel?BLOODL:EDGE,sel?2:1));
            LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(0,-2,1f); lp2.setMargins(0,0,4,0); btn.setLayoutParams(lp2);
            btn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                if(gv && (Build.VERSION.SDK_INT<31||TFTAccessibilityService.instance==null)){
                    Toast.makeText(OverlayService.this,accErrorMsg(),Toast.LENGTH_LONG).show();
                    return;
                }
                pool.setGoldWatch(gv);
                if(gv) goldWatch.startGoldWatch(); else goldWatch.stopGoldWatch();
                showPanel();
            }});
            gwRow.addView(btn);
        }
        root.addView(gwRow);

        ui.addSecHdr(root, Loc.t("SHOP POSITION (hunt)", "상점 위치 (사냥)"), GOLD);

        TextView spHint=new TextView(this);
        spHint.setText(Loc.t("Where THE HUNT starts looking for the shop. It now finds the shop by itself within a few seconds either way — set this only to skip that brief search.", "사냥이 상점을 찾기 시작하는 위치입니다. 이제 몇 초 안에 스스로 찾으므로, 짧은 탐색을 건너뛸 때만 설정하세요."));
        spHint.setTextColor(DIM); spHint.setTextSize(10); spHint.setPadding(2,0,0,8); root.addView(spHint);

        ui.pickRow(root, Loc.ko()?new String[]{"자동","위","아래"}:new String[]{"Auto","Top","Bottom"}, new int[]{0,1,2}, pool.getShopPos(), 14,
            new Ui.PickSetter(){ public void pick(int v){ pool.setShopPos(v); showPanel(); }});

        boolean sl=pool.getSmartLanding();
        TextView slBtn=new TextView(this);
        slBtn.setText((sl?"✓ ":"")+Loc.t("open results after a scan", "스캔 후 결과 탭 열기"));
        slBtn.setTextColor(BONE); slBtn.setTextSize(12); slBtn.setGravity(Gravity.CENTER); slBtn.setPadding(0,11,0,11);
        slBtn.setBackground(ui.box(sl?BLOOD:CARD,6,sl?BLOODL:EDGE,sl?2:1));
        LinearLayout.LayoutParams sll=new LinearLayout.LayoutParams(-1,-2); sll.setMargins(0,0,0,4); slBtn.setLayoutParams(sll);
        slBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ pool.setSmartLanding(!pool.getSmartLanding()); showPanel(); }});
        ui.pressFeedback(slBtn); root.addView(slBtn);
        TextView slHint=new TextView(this); slHint.setText(Loc.t("after a scan, jump to the GOLD tab to see what was read instead of staying on SETUP", "스캔 후 설정 탭에 머무르지 않고 골드 탭으로 이동해 결과를 보여줍니다"));
        slHint.setTextColor(DIM); slHint.setTextSize(10); slHint.setPadding(2,0,2,8); root.addView(slHint);

        ui.addSecHdr(root, Loc.t("SMART SCAN", "스마트 스캔"), GOLD);

        TextView ssInfo=new TextView(this);
        ssInfo.setText(Loc.t("Auto Scan finds units by their health bar and taps the exact spot, so calibration barely matters. Turn off to tap the calibrated grid instead.", "자동 스캔은 체력바로 유닛을 찾아 정확한 위치를 탭하므로 캘리브레이션이 거의 필요 없습니다. 끄면 보정된 그리드를 탭합니다."));
        ssInfo.setTextColor(ASH); ssInfo.setTextSize(10); ssInfo.setPadding(2,0,0,6); root.addView(ssInfo);

        ui.pickRow(root, Loc.ko()?new String[]{"켜짐","꺼짐"}:new String[]{"ON","OFF"}, new int[]{1,0}, pool.getSmartScan()?1:0, 0,
            new Ui.PickSetter(){ public void pick(int v){ pool.setSmartScan(v==1); showPanel(); }});

        root=setupOuter;   // back above the fold — scan essentials stay visible

        ui.addSecHdr(root, Loc.t("FAST SCAN", "고속 스캔"), GOLD);

        TextView fsInfo=new TextView(this);
        fsInfo.setText(scanFastReady
            ? Loc.t("Active — Board Scan and Opp Scan poll the live screen recording instantly, with no 1-second wait between checks.", "활성 — 보드 스캔과 상대 스캔이 1초 대기 없이 실시간 화면 녹화를 즉시 읽습니다.")
            : Loc.t("Keeps a screen-recording permission alive so Board Scan and Opp Scan poll instantly instead of waiting on the screenshot rate limit. One-time permission prompt; off by default.", "화면 녹화 권한을 유지해 스크린샷 속도 제한 없이 즉시 스캔합니다. 한 번만 허용하면 되고 기본은 꺼짐입니다."));
        fsInfo.setTextColor(scanFastReady?GREEN:ASH); fsInfo.setTextSize(10); fsInfo.setPadding(2,0,0,6); root.addView(fsInfo);

        LinearLayout fsRow=new LinearLayout(this); fsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams fsRowLp=new LinearLayout.LayoutParams(-1,-2); fsRowLp.setMargins(0,0,0,14); fsRow.setLayoutParams(fsRowLp);
        String[] fsLabels=Loc.ko()?new String[]{"켜짐","꺼짐"}:new String[]{"ON","OFF"}; boolean[] fsVals={true,false};
        for(int i=0;i<2;i++){
            final boolean fv=fsVals[i];
            TextView btn=new TextView(this); btn.setText(fsLabels[i]);
            btn.setTextColor(BONE); btn.setTextSize(12); btn.setGravity(Gravity.CENTER);
            btn.setPadding(0,10,0,10);
            boolean sel=(scanFastReady==fv);
            btn.setBackground(ui.box(sel?BLOOD:CARD,6,sel?BLOODL:EDGE,sel?2:1));
            LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(0,-2,1f); lp2.setMargins(0,0,4,0); btn.setLayoutParams(lp2);
            btn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                if(fv && !scanFastReady){
                    closePanel();
                    fastScan.startFastScanSetup();
                } else if(!fv && scanFastReady){
                    fastScan.releaseScanCapture();
                    showPanel();
                }
            }});
            fsRow.addView(btn);
        }
        root.addView(fsRow);

        root=advBox;   // Visual ID toggle is a tweakable — below the fold

        ui.addSecHdr(root, Loc.t("INSTANT VISUAL ID", "즉시 시각 인식"), GOLD);

        TextView vidInfo=new TextView(this);
        int sprites=ChampionTemplates.boardTemplateCount();
        vidInfo.setText(Loc.t("Learns champions from popup reads; future scans skip the tap for known units. Uncertain matches still tap. Sprites learned: "+sprites+".", "팝업 판독으로 챔피언을 학습해 아는 유닛은 다음 스캔에서 탭을 생략합니다. 불확실하면 탭합니다. 학습된 스프라이트: "+sprites+"."));
        vidInfo.setTextColor(ASH); vidInfo.setTextSize(10); vidInfo.setPadding(2,0,0,6); root.addView(vidInfo);

        ui.pickRow(root, Loc.ko()?new String[]{"켜짐","꺼짐"}:new String[]{"ON","OFF"}, new int[]{1,0}, pool.getVisualId()?1:0, 0,
            new Ui.PickSetter(){ public void pick(int v){ pool.setVisualId(v==1); showPanel(); }});

        root=setupOuter;   // calibration + everything after stays above the fold

        // ◇ CALIBRATE SCAN
        TextView calDiv=new TextView(this); calDiv.setText("────────────────────");
        calDiv.setTextColor(EDGE); calDiv.setTextSize(8);
        LinearLayout.LayoutParams cdlp=new LinearLayout.LayoutParams(-1,-2); cdlp.setMargins(0,14,0,14); calDiv.setLayoutParams(cdlp);
        root.addView(calDiv);

        String calMode = isPortrait ? Loc.t("PORTRAIT","세로") : Loc.t("LANDSCAPE","가로");
        ui.addSecHdr(root, Loc.t("CALIBRATE SCAN  (", "스캔 캘리브레이션  (") + calMode + ")", GOLD);

        TextView calInfo=new TextView(this);
        calInfo.setText(Loc.t("Optional when Smart Scan is on — Auto Scan finds units by their health bars and does not use these positions. Calibration only sets the grid used as a fallback. Tap SHOW DOTS to see what Smart Scan actually detects.", "스마트 스캔을 켜면 선택 사항입니다 — 자동 스캔은 체력바로 유닛을 찾으므로 이 위치를 쓰지 않습니다. 캘리브레이션은 예비용 그리드만 정합니다. ‘점 표시’를 누르면 스마트 스캔이 실제로 감지하는 위치를 볼 수 있습니다."));
        calInfo.setTextColor(ASH); calInfo.setTextSize(10); calInfo.setPadding(2,0,0,8);
        root.addView(calInfo);

        TextView autoCalBtn=new TextView(this); autoCalBtn.setText(Loc.t("AUTO-CALIBRATE FROM BOARD", "보드 기준 자동 캘리브레이션"));
        autoCalBtn.setTextColor(BONE); autoCalBtn.setTextSize(13); autoCalBtn.setGravity(Gravity.CENTER);
        autoCalBtn.setPadding(0,12,0,12); autoCalBtn.setBackground(ui.box(CARD,6,EDGE,2));
        LinearLayout.LayoutParams acbl=new LinearLayout.LayoutParams(-1,-2); acbl.setMargins(0,0,0,6); autoCalBtn.setLayoutParams(acbl);
        autoCalBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ hexAutoCalibrate(); }});
        root.addView(autoCalBtn);

        TextView autoCalHint=new TextView(this);
        autoCalHint.setText(Loc.t("Instantly places the grid at the board's measured standard position — works in any phase, on any arena. Verify with SHOW DOTS; use ADJUST GRID only if your device needs a nudge.", "보드의 측정된 표준 위치로 그리드를 즉시 배치합니다 — 어느 단계·어느 맵에서도 됩니다. ‘점 표시’로 확인하고, 기기별 미세 조정이 필요할 때만 그리드 조정을 쓰세요."));
        autoCalHint.setTextColor(ASH); autoCalHint.setTextSize(10); autoCalHint.setPadding(2,0,0,10);
        root.addView(autoCalHint);

        // Dev-only testing tool — hidden unless dev mode is unlocked (tap version 7x).
        // Lets the owner validate scanning on a saved screenshot; not for end users,
        // who will test in a live game.
        if(pool.isDevMode()){
            TextView imgScanBtn=new TextView(this); imgScanBtn.setText(Loc.t("SCAN FROM IMAGE (dev test)", "이미지로 스캔 (개발용)"));
            imgScanBtn.setTextColor(BONE); imgScanBtn.setTextSize(13); imgScanBtn.setGravity(Gravity.CENTER);
            imgScanBtn.setPadding(0,12,0,12); imgScanBtn.setBackground(ui.box(CARD,6,ASH,2));
            LinearLayout.LayoutParams isbl=new LinearLayout.LayoutParams(-1,-2); isbl.setMargins(0,0,0,6); imgScanBtn.setLayoutParams(isbl);
            imgScanBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                closePanel();
                try{
                    Intent i=new Intent(OverlayService.this, ImageScanActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }catch(Exception e){ Toast.makeText(OverlayService.this,Loc.t("could not open picker: ","선택기를 열 수 없음: ")+e.getMessage(),Toast.LENGTH_LONG).show(); }
            }});
            root.addView(imgScanBtn);

            TextView imgScanHint=new TextView(this);
            imgScanHint.setText(Loc.t("DEV: pick a saved TFT screenshot and run the full scan on it — OCR readout + detected unit dots over the image. Tap the version label 7x again to hide dev tools.", "개발용: 저장한 TFT 스크린샷을 골라 전체 스캔을 돌립니다 — OCR 판독 + 감지된 유닛 점 표시. 버전 표시를 7번 다시 탭하면 개발 도구를 숨깁니다."));
            imgScanHint.setTextColor(ASH); imgScanHint.setTextSize(10); imgScanHint.setPadding(2,0,0,10);
            root.addView(imgScanHint);

            // DIAGNOSTICS — copyable build/device/state dump for debugging
            LinearLayout diagRow=new LinearLayout(this); diagRow.setOrientation(LinearLayout.HORIZONTAL);
            diagRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView diagHdr=new TextView(this); diagHdr.setText(Loc.t("◇ DIAGNOSTICS", "◇ 진단 정보"));
            diagHdr.setTextColor(GOLD); diagHdr.setTextSize(11); diagHdr.setTypeface(null,android.graphics.Typeface.BOLD);
            diagHdr.setLetterSpacing(0.1f); diagHdr.setPadding(2,0,0,0);
            diagRow.addView(diagHdr, new LinearLayout.LayoutParams(0,-2,1f));
            TextView copyDiag=new TextView(this); copyDiag.setText(Loc.t("⎘ copy", "⎘ 복사"));
            copyDiag.setTextColor(ASH); copyDiag.setTextSize(10); copyDiag.setGravity(Gravity.CENTER);
            copyDiag.setBackground(ui.box(CARD,5,EDGE,1)); copyDiag.setPadding(18,7,18,7);
            ui.pressFeedback(copyDiag);
            copyDiag.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("tft-diagnostics",devDiagnostics()));
                Toast.makeText(OverlayService.this,Loc.t("Diagnostics copied","진단 정보 복사됨"),Toast.LENGTH_SHORT).show();
            }});
            diagRow.addView(copyDiag);
            LinearLayout.LayoutParams drp=new LinearLayout.LayoutParams(-1,-2); drp.setMargins(0,4,0,4); diagRow.setLayoutParams(drp);
            root.addView(diagRow);

            TextView diagBox=new TextView(this); diagBox.setText(devDiagnostics());
            diagBox.setTextColor(ASH); diagBox.setTextSize(9);
            diagBox.setTypeface(android.graphics.Typeface.MONOSPACE);
            diagBox.setBackground(ui.box(CARD,4,EDGE,1)); diagBox.setPadding(10,8,10,8);
            diagBox.setLineSpacing(2,1f);
            LinearLayout.LayoutParams dbxp=new LinearLayout.LayoutParams(-1,-2); dbxp.setMargins(0,0,0,10); diagBox.setLayoutParams(dbxp);
            root.addView(diagBox);
        }

        TextView tapCalBtn=new TextView(this); tapCalBtn.setText(Loc.t("TAP TO CALIBRATE (manual)", "탭해서 캘리브레이션 (수동)"));
        tapCalBtn.setTextColor(BONE); tapCalBtn.setTextSize(13); tapCalBtn.setGravity(Gravity.CENTER);
        tapCalBtn.setPadding(0,12,0,12); tapCalBtn.setBackground(ui.box(BLOOD,6,BLOODL,2));
        LinearLayout.LayoutParams tcbl=new LinearLayout.LayoutParams(-1,-2); tcbl.setMargins(0,0,0,12); tapCalBtn.setLayoutParams(tcbl);
        tapCalBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ startTapCalibration(); }});
        root.addView(tapCalBtn);

        TextView adjGridBtn=new TextView(this); adjGridBtn.setText(Loc.t("ADJUST GRID (drag the dots)", "그리드 조정 (점 드래그)"));
        adjGridBtn.setTextColor(BONE); adjGridBtn.setTextSize(13); adjGridBtn.setGravity(Gravity.CENTER);
        adjGridBtn.setPadding(0,12,0,12); adjGridBtn.setBackground(ui.box(CARD,6,GOLD,2));
        LinearLayout.LayoutParams agbl=new LinearLayout.LayoutParams(-1,-2); agbl.setMargins(0,0,0,4); adjGridBtn.setLayoutParams(agbl);
        adjGridBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ startGridAdjust(); }});
        root.addView(adjGridBtn);

        TextView adjHint=new TextView(this);
        adjHint.setText(Loc.t("Shows every scan dot live over the game. Drag the gold rings until the dots sit on your units, then tap SAVE. The most precise way to calibrate.", "게임 위에 모든 스캔 점을 실시간으로 표시합니다. 금색 고리를 끌어 점을 유닛 위에 맞춘 뒤 저장하세요. 가장 정밀한 보정 방법입니다."));
        adjHint.setTextColor(ASH); adjHint.setTextSize(10); adjHint.setPadding(2,0,0,12);
        root.addView(adjHint);

        // grid nudge: shift the whole saved grid a few pixels per tap with a live
        // dot preview — for when everything is aligned but sits a hair off
        TextView ngLbl=new TextView(this); ngLbl.setText(Loc.t("GRID NUDGE", "그리드 미세 조정"));
        ngLbl.setTextColor(ASH); ngLbl.setTextSize(10); ngLbl.setLetterSpacing(0.08f); ngLbl.setPadding(2,0,0,2);
        root.addView(ngLbl);
        LinearLayout ngRow=new LinearLayout(this); ngRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ngrl=new LinearLayout.LayoutParams(-1,-2); ngrl.setMargins(0,0,0,2); ngRow.setLayoutParams(ngrl);
        String[] ngLabels={"\u25c0","\u25b6","\u25b2","\u25bc"};
        final float[][] ngDelta={{-0.25f,0f},{0.25f,0f},{0f,-0.5f},{0f,0.5f}};
        for(int i=0;i<4;i++){
            final float ndx=ngDelta[i][0], ndy=ngDelta[i][1];
            TextView b=new TextView(this); b.setText(ngLabels[i]);
            b.setTextColor(BONE); b.setTextSize(14); b.setGravity(Gravity.CENTER); b.setPadding(0,10,0,10);
            b.setBackground(ui.box(CARD,6,EDGE,1));
            LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(0,-2,1f); blp.setMargins(i>0?4:0,0,0,0); b.setLayoutParams(blp);
            b.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ nudgeGrid(ndx,ndy); }});
            ui.pressFeedback(b); ngRow.addView(b);
        }
        root.addView(ngRow);
        TextView ngHint=new TextView(this);
        ngHint.setText(Loc.t("shifts the whole grid ~6px per tap and previews the dots \u2014 saved exactly", "탭마다 그리드 전체를 ~6px 이동하고 점을 미리 보여줍니다 \u2014 그대로 저장됨"));
        ngHint.setTextColor(DIM); ngHint.setTextSize(10); ngHint.setPadding(2,0,0,12);
        root.addView(ngHint);

        String[] calLabels=Loc.ko()?new String[]{"보드 위쪽 행","보드 아래쪽 행","보드 왼쪽 끝","보드 오른쪽 끝","벤치 행","벤치 좌우 이동"}:new String[]{"Board top row","Board bottom row","Board left edge","Board right edge","Bench row","Bench L/R shift"};
        final TextView[] calValTvs=new TextView[6];
        for(int ci=0;ci<6;ci++){
            final int cii=ci;
            LinearLayout crow=new LinearLayout(this); crow.setOrientation(LinearLayout.HORIZONTAL);
            crow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams crp=new LinearLayout.LayoutParams(-1,-2); crp.setMargins(0,0,0,5); crow.setLayoutParams(crp);

            TextView clbl=new TextView(this); clbl.setText(calLabels[ci]);
            clbl.setTextColor(ASH); clbl.setTextSize(11);
            clbl.setLayoutParams(new LinearLayout.LayoutParams(0,-2,2.5f)); crow.addView(clbl);

            TextView cMinus=new TextView(this); cMinus.setText("−");
            cMinus.setTextColor(BONE); cMinus.setTextSize(18); cMinus.setGravity(Gravity.CENTER);
            cMinus.setPadding(0,6,0,6); cMinus.setBackground(ui.box(CARD,4,EDGE,1));
            LinearLayout.LayoutParams cmp=new LinearLayout.LayoutParams(0,-2,0.8f); cmp.setMargins(0,0,4,0); cMinus.setLayoutParams(cmp);
            crow.addView(cMinus);

            TextView cValTv=new TextView(this); cValTv.setText(calGet(cii)+"%");
            cValTv.setTextColor(GOLD); cValTv.setTextSize(13); cValTv.setGravity(Gravity.CENTER);
            cValTv.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
            calValTvs[ci]=cValTv; crow.addView(cValTv);

            TextView cPlus=new TextView(this); cPlus.setText("+");
            cPlus.setTextColor(BONE); cPlus.setTextSize(18); cPlus.setGravity(Gravity.CENTER);
            cPlus.setPadding(0,6,0,6); cPlus.setBackground(ui.box(CARD,4,EDGE,1));
            LinearLayout.LayoutParams cpp=new LinearLayout.LayoutParams(0,-2,0.8f); cpp.setMargins(4,0,0,0); cPlus.setLayoutParams(cpp);
            crow.addView(cPlus);

            cMinus.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ calSet(cii,calGet(cii)-1); calValTvs[cii].setText(calGet(cii)+"%"); }});
            cPlus.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ calSet(cii,calGet(cii)+1); calValTvs[cii].setText(calGet(cii)+"%"); }});
            root.addView(crow);
        }

        LinearLayout calBtnRow=new LinearLayout(this); calBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cbrp=new LinearLayout.LayoutParams(-1,-2); cbrp.setMargins(0,10,0,4); calBtnRow.setLayoutParams(cbrp);

        TextView showDots=new TextView(this); showDots.setText(Loc.t("SHOW DOTS", "점 표시"));
        showDots.setTextColor(BONE); showDots.setTextSize(12); showDots.setGravity(Gravity.CENTER);
        showDots.setPadding(0,10,0,10); showDots.setBackground(ui.box(CARD,6,EDGE,2));
        LinearLayout.LayoutParams sdlp=new LinearLayout.LayoutParams(0,-2,1f); sdlp.setMargins(0,0,4,0); showDots.setLayoutParams(sdlp);
        showDots.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ closePanel(); showProbeDots(); }});
        calBtnRow.addView(showDots);

        TextView alignRep=new TextView(this); alignRep.setText(Loc.t("SAVE ALIGNMENT REPORT", "정렬 리포트 저장"));
        alignRep.setTextColor(BONE); alignRep.setTextSize(12); alignRep.setGravity(Gravity.CENTER);
        alignRep.setPadding(0,11,0,11); alignRep.setBackground(ui.box(CARD,6,GOLD,1));
        LinearLayout.LayoutParams arl=new LinearLayout.LayoutParams(-1,-2); arl.setMargins(0,4,0,2); alignRep.setLayoutParams(arl);
        alignRep.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if(Build.VERSION.SDK_INT<31||TFTAccessibilityService.instance==null){
                Toast.makeText(OverlayService.this,accErrorMsg(),Toast.LENGTH_LONG).show(); return;
            }
            closePanel(); saveAlignmentReport();
        }});
        ui.pressFeedback(alignRep); root.addView(alignRep);
        TextView arHint=new TextView(this);
        arHint.setText(Loc.t("saves a screenshot with the grid, the detected units and their pixel offsets drawn on it — the ground truth for fixing any misalignment", "그리드·감지된 유닛·픽셀 오프셋을 그린 스크린샷을 저장합니다 — 어긋남을 고칠 때 기준이 됩니다"));
        arHint.setTextColor(DIM); arHint.setTextSize(10); arHint.setPadding(2,0,2,10); root.addView(arHint);

        TextView resetCal=new TextView(this); resetCal.setText(Loc.t("RESET", "초기화"));
        resetCal.setTextColor(BONE); resetCal.setTextSize(12); resetCal.setGravity(Gravity.CENTER);
        resetCal.setPadding(0,10,0,10); resetCal.setBackground(ui.box(CARD,6,BLOOD,1));
        resetCal.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        resetCal.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if(isPortrait) pool.resetPortraitCalibration(); else pool.resetCalibration();
            mode=4; showPanel();
        }});
        calBtnRow.addView(resetCal);
        root.addView(calBtnRow);

        TextView calHint=new TextView(this);
        calHint.setText(Loc.t("Red = board probes  ·  Blue = bench  ·  dots vanish after 5s", "빨강 = 보드 지점  ·  파랑 = 벤치  ·  점은 5초 후 사라짐"));
        calHint.setTextColor(DIM); calHint.setTextSize(10); calHint.setPadding(2,2,0,0);
        root.addView(calHint);

        // Smart Scan dot height: a vertical nudge for when the detected dots sit
        // uniformly above or below the units. ▼ moves them down, ▲ up; each tap
        // re-previews live with SHOW DOTS so you can dial it onto your champs.
        TextView nudgeHdr=new TextView(this); nudgeHdr.setText(Loc.t("◇ SMART SCAN DOT HEIGHT", "◇ 스마트 스캔 점 높이"));
        nudgeHdr.setTextColor(GOLD); nudgeHdr.setTextSize(11); nudgeHdr.setTypeface(null,android.graphics.Typeface.BOLD);
        nudgeHdr.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams nhl=new LinearLayout.LayoutParams(-1,-2); nhl.setMargins(2,16,0,4); nudgeHdr.setLayoutParams(nhl);
        root.addView(nudgeHdr);

        LinearLayout nudgeRow=new LinearLayout(this); nudgeRow.setOrientation(LinearLayout.HORIZONTAL);
        nudgeRow.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));

        TextView nUp=new TextView(this); nUp.setText(Loc.t("▲ up", "▲ 위로"));
        nUp.setTextColor(BONE); nUp.setTextSize(13); nUp.setGravity(Gravity.CENTER);
        nUp.setPadding(0,12,0,12); nUp.setBackground(ui.box(CARD,6,EDGE,2));
        LinearLayout.LayoutParams nul=new LinearLayout.LayoutParams(0,-2,1f); nul.setMargins(0,0,4,0); nUp.setLayoutParams(nul);

        final TextView nVal=new TextView(this);
        nVal.setText((pool.getSmartNudgeY()>0?"+":"")+pool.getSmartNudgeY()+"%");
        nVal.setTextColor(pool.getSmartNudgeY()==0?ASH:GOLD); nVal.setTextSize(15);
        nVal.setTypeface(null,android.graphics.Typeface.BOLD); nVal.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nvl=new LinearLayout.LayoutParams(0,-2,0.8f); nVal.setLayoutParams(nvl);

        TextView nDown=new TextView(this); nDown.setText(Loc.t("▼ down", "▼ 아래로"));
        nDown.setTextColor(BONE); nDown.setTextSize(13); nDown.setGravity(Gravity.CENTER);
        nDown.setPadding(0,12,0,12); nDown.setBackground(ui.box(CARD,6,EDGE,2));
        LinearLayout.LayoutParams ndl=new LinearLayout.LayoutParams(0,-2,1f); ndl.setMargins(4,0,0,0); nDown.setLayoutParams(ndl);

        nUp.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            pool.setSmartNudgeY(pool.getSmartNudgeY()-1); buzz(); closePanel(); showProbeDots();
        }});
        nDown.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            pool.setSmartNudgeY(pool.getSmartNudgeY()+1); buzz(); closePanel(); showProbeDots();
        }});
        nudgeRow.addView(nUp); nudgeRow.addView(nVal); nudgeRow.addView(nDown);
        root.addView(nudgeRow);

        TextView nudgeHint=new TextView(this);
        nudgeHint.setText(Loc.t("If the red dots sit above or below your units, nudge until they land on the champ bodies. Each tap previews the dots live.", "빨간 점이 유닛 위나 아래에 있으면 챔피언 몸체에 올 때까지 조정하세요. 탭할 때마다 실시간으로 미리 보여줍니다."));
        nudgeHint.setTextColor(DIM); nudgeHint.setTextSize(10); nudgeHint.setPadding(2,2,0,0);
        root.addView(nudgeHint);

    }

    // ---- auto-calibrate ----

    // AUTO-CALIBRATE: apply the measured standard board position instantly.
    // This used to run a teal hex-outline detector on a screenshot, but arenas
    // with teal scenery (water, foliage) biased the detected bounding box and it
    // repeatedly saved misaligned grids (dots scattered; whole
    // grid shifted ~130px right by pond water). The standard model is measured
    // from the game's real hex mesh and height-fit, so it IS the board on any
    // device — detection added risk, not accuracy. ADJUST GRID remains for
    // per-device fine-tuning at 0.1% precision.
    private void hexAutoCalibrate(){
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int W=dm.widthPixels, H=dm.heightPixels;
        if(W<=H){ Toast.makeText(this,Loc.t("Rotate to landscape first","먼저 가로 방향으로 돌려 주세요"),Toast.LENGTH_LONG).show(); return; }
        closePanel();
        applyStandardGrid(W,H,"user tap");
    }




    // Apply the measured standard grid (HexGrid.standardAnchors) and clear any
    // stale overrides. Saved via the float-precision setters — integer percent
    // storage would round by up to ±14px on a 2712px screen.
    private void applyStandardGrid(int W,int H,String why){
        pool.clearLandscapeGridCal();
        pool.clearRowSpacing();   // stale explicit spacing would override the projective rows
        pool.clearBenchCal();     // a hand-dragged bench span otherwise survives every reset
        // save the measured standard anchors at full precision — the fallback
        // model computes the same values, but persisting them keeps every
        // reader (incl. rows top/bot) on the fresh numbers
        float[] a=HexGrid.standardAnchors(W,H);
        pool.setLandscapeGridF(a[2]*100f/H, a[5]*100f/H,
                a[0]*100f/W, a[1]*100f/W, a[3]*100f/W, a[4]*100f/W);
        addScanLog("hexCal: "+why+" — standard measured grid applied");
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->
            showGridDots("STANDARD GRID APPLIED · nudge or ADJUST GRID to fine-tune"));
    }


    // Shift the whole saved landscape grid by (dx %W, dy %H) and preview the
    // dots. Starts from the measured standard grid when nothing is saved yet.
    // Float-precision storage keeps every tap exact.
    private void nudgeGrid(float dxPctW, float dyPctH){
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int W=dm.widthPixels, H=dm.heightPixels;
        if(W<=H){ Toast.makeText(this,Loc.t("Rotate to landscape first","먼저 가로 방향으로 돌려 주세요"),Toast.LENGTH_SHORT).show(); return; }
        if(!pool.hasLandscapeGridCal()){
            float[] a=HexGrid.standardAnchors(W,H);
            pool.setLandscapeGridF(a[2]*100f/H, a[5]*100f/H,
                    a[0]*100f/W, a[1]*100f/W, a[3]*100f/W, a[4]*100f/W);
        }
        pool.setLandscapeGridF(
                pool.getBoardTopPctF()+dyPctH,     pool.getBoardBotPctF()+dyPctH,
                pool.getBoardTopLeftPctF()+dxPctW, pool.getBoardTopRightPctF()+dxPctW,
                pool.getBoardBotLeftPctF()+dxPctW, pool.getBoardBotRightPctF()+dxPctW);
        addScanLog(String.format(java.util.Locale.US,
                "grid nudge: dx=%.2f%%W dy=%.2f%%H", dxPctW, dyPctH));
        buzz(); closePanel(); showGridDots("GRID NUDGE · check the dots, nudge again if needed");
    }

    // ---- tap-to-calibrate ----

    private void startTapCalibration(){
        calStep=1;
        calTapMarks.clear();
        calDebugLine="";
        closePanel();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
            new Runnable(){ public void run(){ showCalCaptureOverlay(); }}, 300);
    }

    @SuppressWarnings("deprecation")
    private void showCalCaptureOverlay(){
        hideCalCaptureView();
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        final int sw=dm.widthPixels, sh=dm.heightPixels;
        final float spx=getResources().getDisplayMetrics().scaledDensity;

        calCaptureView=new View(OverlayService.this){
            private final android.graphics.Paint bgP=new android.graphics.Paint();
            private final android.graphics.Paint txtP=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas canvas){
                int W=getWidth(), H=getHeight();
                bgP.setColor(0x44000000);
                canvas.drawRect(0,0,W,H,bgP);

                // crosshairs for every tap captured so far — confirms WHERE the tap registered
                txtP.setTextAlign(android.graphics.Paint.Align.CENTER);
                for(int i=0;i<calTapMarks.size();i++){
                    float[] m=calTapMarks.get(i);
                    txtP.setStyle(android.graphics.Paint.Style.STROKE);
                    txtP.setStrokeWidth(3); txtP.setColor(0xFF39FF14);
                    canvas.drawCircle(m[0],m[1],26,txtP);
                    canvas.drawLine(m[0]-40,m[1],m[0]+40,m[1],txtP);
                    canvas.drawLine(m[0],m[1]-40,m[0],m[1]+40,txtP);
                    txtP.setStyle(android.graphics.Paint.Style.FILL);
                    txtP.setColor(0xFF39FF14); txtP.setTextSize(13*spx);
                    canvas.drawText(String.valueOf(i+1),m[0],m[1]-32,txtP);
                }

                float barH=H*0.20f;
                bgP.setColor(0xF00B0709);
                canvas.drawRect(0,0,W,barH,bgP);
                txtP.setStyle(android.graphics.Paint.Style.FILL);
                txtP.setTextSize(11*spx);
                txtP.setColor(0xFF7A6B60);
                String stepLabel, stepMsg;
                switch(calStep){
                    case 1: stepLabel="STEP 1 OF 5 — TAP TO CALIBRATE"; stepMsg="Tap the BACK row, LEFT-most unit"; break;
                    case 2: stepLabel="STEP 2 OF 5 — TAP TO CALIBRATE"; stepMsg="Tap the BACK row, RIGHT-most unit"; break;
                    case 3: stepLabel="STEP 3 OF 5 — TAP TO CALIBRATE"; stepMsg="Tap the FRONT row, LEFT-most unit"; break;
                    case 4: stepLabel="STEP 4 OF 5 — TAP TO CALIBRATE"; stepMsg="Tap the FRONT row, RIGHT-most unit"; break;
                    case 5: stepLabel="STEP 5 OF 5 — TAP TO CALIBRATE"; stepMsg="Tap any BENCH unit (or skip below)"; break;
                    default: stepLabel=""; stepMsg="";
                }
                canvas.drawText(stepLabel, W/2f, barH*0.30f, txtP);
                txtP.setTextSize(14*spx);
                txtP.setColor(0xFFE0D5C0);
                txtP.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                canvas.drawText(stepMsg, W/2f, barH*0.58f, txtP);
                txtP.setTypeface(android.graphics.Typeface.DEFAULT);
                // live debug readout: window size + last tap px/percent
                txtP.setTextSize(9*spx);
                txtP.setColor(0xFFC9A227);
                String dbg="view "+W+"x"+H+(calDebugLine.isEmpty()?"":"   "+calDebugLine);
                canvas.drawText(dbg, W/2f, barH*0.85f, txtP);

                float cancelTop=H*0.88f;
                bgP.setColor(0xF00B0709);
                canvas.drawRect(0,cancelTop,W,H,bgP);
                txtP.setTextSize(13*spx);
                txtP.setColor(BLOODL);
                canvas.drawText(calStep==5?"SKIP BENCH":"CANCEL", W/2f, (cancelTop+H)/2f+5*spx, txtP);
            }
            @Override public boolean onTouchEvent(android.view.MotionEvent e){
                if(e.getAction()==android.view.MotionEvent.ACTION_UP){
                    int W=getWidth(), H=getHeight();
                    float vx=e.getX(), vy=e.getY();
                    if(vy>=H*0.88f){
                        if(calStep==5) finishCalibration();
                        else{ calStep=0; hideCalCaptureView(); mode=4; showPanel(); }
                    } else if(vy<=H*0.20f){
                        // tapped inside the instruction banner — ignore
                    } else {
                        // view-local coords map 1:1 to the probe-dots window (same size, same 0,0 origin)
                        calTapMarks.add(new float[]{vx,vy});
                        int xPct=Math.round(vx*100/W);
                        int yPct=Math.round(vy*100/H);
                        calDebugLine="tap "+(int)vx+","+(int)vy+" = "+xPct+"%,"+yPct+"%";
                        handleCalTap(xPct,yPct,W>H?false:true);
                    }
                }
                return true;
            }
        };
        calCaptureView.setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        WindowManager.LayoutParams clp=new WindowManager.LayoutParams(
            sw,sh,0,0,
            Build.VERSION.SDK_INT>=26
                ?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                :WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        clp.gravity=Gravity.TOP|Gravity.LEFT;
        try{ wm.addView(calCaptureView,clp); }catch(Exception ex){ calCaptureView=null; }
    }

    // xPct/yPct are already in the probe-dots coordinate space (0-100 of the same window)
    private void handleCalTap(int xPct, int yPct, boolean portrait){
        if(calStep==1){
            // Step 1: back-row, leftmost unit (column 0) — store its center directly
            calTmpTopY = yPct; calTmpTopLeft = xPct;
            if(portrait) pool.setPortraitBoardTopPct(yPct);
            else pool.setBoardTopPct(yPct);
            calStep=2; if(calCaptureView!=null) calCaptureView.invalidate();
        } else if(calStep==2){
            // Step 2: back-row, rightmost unit (column 6, same row) — store its center directly
            calTmpTopRight = xPct;
            calStep=3; if(calCaptureView!=null) calCaptureView.invalidate();
        } else if(calStep==3){
            // Step 3: front-row, leftmost unit (column 0) — measured directly.
            // TFT's hex grid staggers alternating rows sideways (pointy-top hexes), so the
            // old approach of inferring this corner via left-right symmetry was wrong —
            // the board is NOT a simple symmetric trapezoid. Tap it for real instead.
            calTmpBotY = yPct; calTmpBotLeft = xPct;
            calStep=4; if(calCaptureView!=null) calCaptureView.invalidate();
        } else if(calStep==4){
            // Step 4: front-row, rightmost unit (column 6) — all 4 corners now measured directly.
            // We store the raw column-0 / column-6 hex CENTERS for the back and front rows
            // (not edges — buildProbeGrid interpolates column centers directly between them,
            // and also derives the row-stagger amount from how these centers differ).
            int topLeft  = calTmpTopLeft;
            int topRight = calTmpTopRight;
            int botLeft  = calTmpBotLeft;
            int botRight = xPct;
            int boardTopPct = calTmpTopY;
            int boardBotPct = calTmpBotY;

            // Tap-order safety: if the front row was tapped before the back row, the
            // "back" Y lands below the "front" Y and the perspective grid runs backwards
            // (rows bunch up at the front). Swap rows so back is always the upper one.
            if(boardTopPct > boardBotPct){
                int t=boardTopPct; boardTopPct=boardBotPct; boardBotPct=t;
                t=topLeft;  topLeft=botLeft;   botLeft=t;
                t=topRight; topRight=botRight; botRight=t;
            }

            if(portrait){
                pool.setPortraitBoardTopPct(boardTopPct);
                pool.setPortraitBoardBotPct(boardBotPct);
                pool.setPortraitBoardTopLeftPct(topLeft); pool.setPortraitBoardTopRightPct(topRight);
                pool.setPortraitBoardBotLeftPct(botLeft); pool.setPortraitBoardBotRightPct(botRight);
                pool.setPortraitBoardLeftPct((topLeft+botLeft)/2);
                pool.setPortraitBoardRightPct((topRight+botRight)/2);
            } else {
                pool.setBoardTopPct(boardTopPct);
                pool.setBoardBotPct(boardBotPct);
                pool.setBoardTopLeftPct(topLeft); pool.setBoardTopRightPct(topRight);
                pool.setBoardBotLeftPct(botLeft); pool.setBoardBotRightPct(botRight);
                pool.setBoardLeftPct((topLeft+botLeft)/2);
                pool.setBoardRightPct((topRight+botRight)/2);
            }
            calDebugLine = "tL:"+topLeft+"% tR:"+topRight+"% bL:"+botLeft+"% bR:"+botRight+"%";
            calStep=5; if(calCaptureView!=null) calCaptureView.invalidate();
        } else if(calStep==5){
            if(portrait) pool.setPortraitBenchYPct(yPct);
            else pool.setBenchYPct(yPct);
            finishCalibration();
        }
    }

    private void finishCalibration(){
        calStep=0;
        hideCalCaptureView();
        isPortrait=false; // will be recalculated in showPanel()
        mode=4; showPanel();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
            new Runnable(){ public void run(){ showProbeDots(); }}, 400);
    }

    private void hideCalCaptureView(){
        if(calCaptureView!=null){ try{ wm.removeView(calCaptureView); }catch(Exception e){} calCaptureView=null; }
    }

    // ---- adjust-grid: drag-based visual calibration ----

    private void startGridAdjust(){
        closePanel();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
            new Runnable(){ public void run(){ showGridAdjustOverlay(); }}, 300);
    }

    @SuppressWarnings("deprecation")
    private void showGridAdjustOverlay(){
        hideGridAdjustView();
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        final int sw=dm.widthPixels, sh=dm.heightPixels;
        final boolean portrait = sh > sw;
        final float spx=getResources().getDisplayMetrics().scaledDensity;
        final float grabR=42*getResources().getDisplayMetrics().density; // handle grab radius

        gridAdjustView=new View(OverlayService.this){
            // working copies in percent; written to Pool only on SAVE
            float wTop, wBot, wTL, wTR, wBL, wBR, wBenchY, wBenchL, wBenchR;
            float wF1, wF2; // middle-row spacing, percent of back-to-front span
            { // init from saved calibration for the current orientation
                if(portrait){
                    wTop=pool.getPortraitBoardTopPct();      wBot=pool.getPortraitBoardBotPct();
                    wTL =pool.getPortraitBoardTopLeftPct();  wTR =pool.getPortraitBoardTopRightPct();
                    wBL =pool.getPortraitBoardBotLeftPct();  wBR =pool.getPortraitBoardBotRightPct();
                    wBenchY=pool.getPortraitBenchYPct();
                    wF1=pool.getPortraitRowF1Pct();          wF2=pool.getPortraitRowF2Pct();
                    wBenchL=pool.getPortraitBenchLeftPct();  wBenchR=pool.getPortraitBenchRightPct();
                } else {
                    if(pool.hasLandscapeGridCal()){
                        wTop=pool.getBoardTopPctF();     wBot=pool.getBoardBotPctF();
                        wTL =pool.getBoardTopLeftPctF();  wTR =pool.getBoardTopRightPctF();
                        wBL =pool.getBoardBotLeftPctF();  wBR =pool.getBoardBotRightPctF();
                    } else {
                        // no saved grid: start from the same measured standard model
                        // the tap grid uses, so the rings open on the dots
                        float[] a=HexGrid.standardAnchors(sw,sh);
                        wTL=a[0]*100f/sw; wTR=a[1]*100f/sw; wTop=a[2]*100f/sh;
                        wBL=a[3]*100f/sw; wBR=a[4]*100f/sw; wBot=a[5]*100f/sh;
                    }
                    wBenchY=pool.getBenchYPct();
                    wF1=pool.getRowF1PctF();         wF2=pool.getRowF2PctF();
                    wBenchL=pool.getBenchLeftPct();  wBenchR=pool.getBenchRightPct();
                }
                if(wTop>wBot){ float t=wTop; wTop=wBot; wBot=t;
                               t=wTL; wTL=wBL; wBL=t;  t=wTR; wTR=wBR; wBR=t; }
                // no explicit bench span saved yet: use the measured standard bench
                // (9 centered slots, pitch 0.141xH) — same values the scan taps
                if(wBenchL<0 || wBenchR<=wBenchL){
                    if(!portrait){
                        float[] bs=HexGrid.standardBench(sw,sh);
                        wBenchL=bs[0]*100f/sw; wBenchR=bs[1]*100f/sw; wBenchY=bs[2]*100f/sh;
                    } else {
                        float halfGap=(wBR-wBL)/12f;
                        wBenchL=wBL-halfGap; wBenchR=wBR+halfGap;
                    }
                }
                // row spacing on auto (-1): show the projective values so the
                // handles start where the taps actually land
                if(wF1<0 || wF2<=wF1){
                    float[] af=HexGrid.autoRowFractions(wTR-wTL, wBR-wBL);
                    wF1=af[0]*100f; wF2=af[1]*100f;
                }
            }
            int dragIdx=-1;       // 0..3 corners, 4..5 row spacing, 6..7 bench ends, -1 none
            boolean downOnBar=false; boolean downOnSave=false;
            private final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            // handle positions in px:
            // 0=back-left 1=back-right 2=front-left 3=front-right
            // 4=row-2 spacing 5=row-3 spacing 6=bench-left 7=bench-right
            private float[] handleX(int i){
                float topY=sh*wTop/100f, botY=sh*wBot/100f;
                switch(i){
                    case 0: return new float[]{sw*wTL/100f, topY};
                    case 1: return new float[]{sw*wTR/100f, topY};
                    case 2: return new float[]{sw*wBL/100f, botY};
                    case 3: return new float[]{sw*wBR/100f, botY};
                    case 4: case 5: {
                        // ring sits mid-row on the actual (staggered) hex row
                        float[][][] g=HexGrid.player(sw*wTL/100f, sw*wTR/100f, topY,
                                sw*wBL/100f, sw*wBR/100f, botY, wF1/100f, wF2/100f);
                        int row=(i==4)?1:2;
                        return new float[]{(g[row][0][0]+g[row][6][0])/2f, g[row][0][1]};
                    }
                    case 6: return new float[]{sw*wBenchL/100f, sh*wBenchY/100f};
                    default: return new float[]{sw*wBenchR/100f, sh*wBenchY/100f};
                }
            }

            @Override protected void onDraw(android.graphics.Canvas canvas){
                int W=getWidth(), H=getHeight();
                p.setStyle(android.graphics.Paint.Style.FILL);
                p.setColor(0x26000000);
                canvas.drawRect(0,0,W,H,p);

                // probe dots — same HexGrid model as buildProbeGrid (honeycomb
                // stagger included) so what you see is exactly what taps
                float topY=H*wTop/100f, botY=H*wBot/100f;
                float tlx=W*wTL/100f, trx=W*wTR/100f, blx=W*wBL/100f, brx=W*wBR/100f;
                float[][][] g=HexGrid.player(tlx,trx,topY, blx,brx,botY, wF1/100f, wF2/100f);
                p.setColor(0xFFE03131);
                for(int row=0;row<4;row++)
                    for(int col=0;col<7;col++)
                        canvas.drawCircle(g[row][col][0], g[row][col][1], 7, p);
                // bench dots (blue) — span runs between the two bench end handles
                float bLx=W*wBenchL/100f, bRx=W*wBenchR/100f;
                float bY=H*wBenchY/100f;
                p.setColor(0xFF3B82F6);
                for(int col=0;col<9;col++){
                    float cx=bLx+(col+0.5f)*(bRx-bLx)/9f;
                    canvas.drawCircle(cx,bY,7,p);
                }

                // drag handles: gold rings — 4 corners, 2 middle-row spacing, 2 bench ends
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(4);
                for(int i=0;i<8;i++){
                    float[] hp=handleX(i);
                    p.setColor(i==dragIdx?0xFFFFE066:0xFFC9A227);
                    canvas.drawCircle(hp[0],hp[1],26,p);
                    canvas.drawCircle(hp[0],hp[1],34,p);
                }

                // banner
                p.setStyle(android.graphics.Paint.Style.FILL);
                float barH=H*0.115f;
                p.setColor(0xF00B0709);
                canvas.drawRect(0,0,W,barH,p);
                p.setTextAlign(android.graphics.Paint.Align.CENTER);
                p.setColor(0xFFE0D5C0); p.setTextSize(13*spx);
                p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                canvas.drawText("ADJUST GRID", W/2f, barH*0.42f, p);
                p.setTypeface(android.graphics.Typeface.DEFAULT);
                p.setColor(0xFF7A6B60); p.setTextSize(10*spx);
                canvas.drawText("Drag the 4 corner rings onto the hex centres · middle rings adjust row spacing · SAVE when dots sit on champions", W/2f, barH*0.78f, p);

                // bottom bar: SAVE | CANCEL
                float btnTop=H*0.90f;
                p.setColor(0xF00B0709);
                canvas.drawRect(0,btnTop,W,H,p);
                p.setColor(0xFF39FF14); p.setTextSize(14*spx);
                canvas.drawText("SAVE", W*0.25f, (btnTop+H)/2f+5*spx, p);
                p.setColor(BLOODL);
                canvas.drawText("CANCEL", W*0.75f, (btnTop+H)/2f+5*spx, p);
                p.setColor(0xFF3A2024);
                canvas.drawRect(W/2f-1,btnTop+10,W/2f+1,H-10,p);
            }

            @Override public boolean onTouchEvent(android.view.MotionEvent e){
                int W=getWidth(), H=getHeight();
                float x=e.getX(), y=e.getY();
                int a=e.getAction();
                if(a==android.view.MotionEvent.ACTION_DOWN){
                    // handles win over the bottom bar — the bench handle can sit inside it
                    dragIdx=-1;
                    float best=grabR;
                    for(int i=0;i<8;i++){
                        float[] hp=handleX(i);
                        float d=(float)Math.hypot(x-hp[0],y-hp[1]);
                        if(d<best){ best=d; dragIdx=i; }
                    }
                    downOnBar = dragIdx<0 && y>=H*0.90f;
                    downOnSave = downOnBar && x<W/2f;
                    invalidate();
                    return true;
                } else if(a==android.view.MotionEvent.ACTION_MOVE){
                    if(dragIdx>=0){
                        float xp=Math.max(1f,Math.min(99f,x*100f/W));
                        float yp=Math.max(1f,Math.min(99f,y*100f/H));
                        switch(dragIdx){
                            case 0: wTL=xp; wTop=yp; break;
                            case 1: wTR=xp; wTop=yp; break;
                            case 2: wBL=xp; wBot=yp; break;
                            case 3: wBR=xp; wBot=yp; break;
                            case 4: case 5: {
                                // row spacing: convert drag Y to a fraction of the span
                                float span=wBot-wTop;
                                if(span>1f){
                                    float f=Math.max(5f,Math.min(95f,(yp-wTop)*100f/span));
                                    if(dragIdx==4) wF1=f; else wF2=f;
                                }
                                break;
                            }
                            case 6:
                                wBenchL=xp;
                                wBenchY=Math.max(50f,Math.min(95f,yp));
                                break;
                            default:
                                wBenchR=xp;
                                wBenchY=Math.max(50f,Math.min(95f,yp));
                        }
                        invalidate();
                    }
                    return true;
                } else if(a==android.view.MotionEvent.ACTION_UP){
                    if(dragIdx>=0){ dragIdx=-1; invalidate(); return true; }
                    if(downOnBar && y>=H*0.90f){
                        if(downOnSave && x<W/2f){
                            // normalize: back row must be the upper one, row 2 above row 3,
                            // bench left end left of the right end
                            if(wTop>wBot){ float t=wTop; wTop=wBot; wBot=t;
                                           t=wTL; wTL=wBL; wBL=t;  t=wTR; wTR=wBR; wBR=t; }
                            if(wF1>wF2){ float t=wF1; wF1=wF2; wF2=t; }
                            if(wBenchL>wBenchR){ float t=wBenchL; wBenchL=wBenchR; wBenchR=t; }
                            if(portrait){
                                pool.setPortraitBoardTopPct(Math.round(wTop));
                                pool.setPortraitBoardBotPct(Math.round(wBot));
                                pool.setPortraitBoardTopLeftPct(Math.round(wTL));
                                pool.setPortraitBoardTopRightPct(Math.round(wTR));
                                pool.setPortraitBoardBotLeftPct(Math.round(wBL));
                                pool.setPortraitBoardBotRightPct(Math.round(wBR));
                                pool.setPortraitBoardLeftPct(Math.round((wTL+wBL)/2f));
                                pool.setPortraitBoardRightPct(Math.round((wTR+wBR)/2f));
                                pool.setPortraitBenchYPct(Math.round(wBenchY));
                                pool.setPortraitRowF1Pct(Math.round(wF1));
                                pool.setPortraitRowF2Pct(Math.round(wF2));
                                pool.setPortraitBenchLeftPct(Math.round(wBenchL));
                                pool.setPortraitBenchRightPct(Math.round(wBenchR));
                            } else {
                                // full precision: integer rounding (±0.5% = ±14px on a
                                // 2712px screen) would quantize away a careful adjustment
                                pool.setLandscapeGridF(wTop,wBot,wTL,wTR,wBL,wBR);
                                pool.setRowSpacingF(wF1,wF2);
                                pool.setBoardLeftPct(Math.round((wTL+wBL)/2f));
                                pool.setBoardRightPct(Math.round((wTR+wBR)/2f));
                                pool.setBenchYPct(Math.round(wBenchY));
                                pool.setBenchLeftPct(Math.round(wBenchL));
                                pool.setBenchRightPct(Math.round(wBenchR));
                            }
                            Toast.makeText(OverlayService.this,Loc.t("Grid saved","그리드 저장됨"),Toast.LENGTH_SHORT).show();
                        }
                        hideGridAdjustView();
                        mode=4; showPanel();
                    }
                    return true;
                }
                return true;
            }
        };
        WindowManager.LayoutParams glp=new WindowManager.LayoutParams(
            sw,sh,0,0,
            Build.VERSION.SDK_INT>=26
                ?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                :WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        glp.gravity=Gravity.TOP|Gravity.LEFT;
        try{ wm.addView(gridAdjustView,glp); }catch(Exception ex){ gridAdjustView=null; }
    }

    private void hideGridAdjustView(){
        if(gridAdjustView!=null){ try{ wm.removeView(gridAdjustView); }catch(Exception e){} gridAdjustView=null; }
    }

    private int calGet(int idx){
        if(isPortrait) switch(idx){
            case 0: return pool.getPortraitBoardTopPct();
            case 1: return pool.getPortraitBoardBotPct();
            case 2: return pool.getPortraitBoardLeftPct();
            case 3: return pool.getPortraitBoardRightPct();
            case 4: return pool.getPortraitBenchYPct();
            default: return pool.getBenchXOffsetPct();
        }
        switch(idx){
            case 0: return pool.getBoardTopPct();
            case 1: return pool.getBoardBotPct();
            case 2: return pool.getBoardLeftPct();
            case 3: return pool.getBoardRightPct();
            case 4: return pool.getBenchYPct();
            default: return pool.getBenchXOffsetPct();
        }
    }
    private void calSet(int idx, int val){
        if(isPortrait) switch(idx){
            case 0: pool.setPortraitBoardTopPct(val); return;
            case 1: pool.setPortraitBoardBotPct(val); return;
            case 2: pool.setPortraitBoardLeftPct(val); return;
            case 3: pool.setPortraitBoardRightPct(val); return;
            case 4: pool.setPortraitBenchYPct(val); return;
            default: pool.setBenchXOffsetPct(val); return;
        }
        switch(idx){
            case 0: pool.setBoardTopPct(val); break;
            case 1: pool.setBoardBotPct(val); break;
            case 2: pool.setBoardLeftPct(val); break;
            case 3: pool.setBoardRightPct(val); break;
            case 4: pool.setBenchYPct(val); break;
            default: pool.setBenchXOffsetPct(val); break;
        }
    }

    // ALIGNMENT REPORT: one screenshot annotated with everything the scan
    // believes — grid dots (red board / blue bench), detected health-bar tap
    // points (green), and a delta line+px label from each detection to its
    // nearest grid dot. Saved as PNG to Pictures/TFTScryer so the image itself
    // is the calibration ground truth instead of eyeballed screenshots.
    @SuppressWarnings({"deprecation","NewApi"})
    private void saveAlignmentReport(){
        final TFTAccessibilityService svc=TFTAccessibilityService.instance;
        setOverlayShotHidden(true);
        boardHandler.postDelayed(new Runnable(){ public void run(){
        try{
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback(){
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                        setOverlayShotHidden(false);
                        try{
                            android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                            Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                            Bitmap bmp=hw.copy(Bitmap.Config.ARGB_8888,true);
                            hb.close(); hw.recycle();
                            renderAlignmentReport(bmp);
                        }catch(Exception e){ addScanLog("ERR align report: "+e.getMessage()); }
                    }
                    @Override public void onFailure(int errorCode){
                        setOverlayShotHidden(false);
                        addScanLog("ERR align report shot: "+errorCode);
                    }
                });
        }catch(Exception e){ setOverlayShotHidden(false); addScanLog("ERR align report: "+e.getMessage()); }
        }}, 150);
    }

    private void renderAlignmentReport(Bitmap bmp){
        int w=bmp.getWidth(), h=bmp.getHeight();
        android.graphics.Canvas cv=new android.graphics.Canvas(bmp);
        android.graphics.Paint pt=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        java.util.List<int[]> grid=buildProbeGrid(w,h);
        int boardCount=autoTapBoardProbeCount;
        java.util.List<int[]> det=null;
        try{ det=detectHealthBarUnits(bmp); }catch(Exception e){ addScanLog("health-bar detect failed: "+e); }

        // grid dots
        pt.setTextSize(Math.max(18f, h*0.018f));
        for(int i=0;i<grid.size();i++){
            int[] g=grid.get(i);
            boolean bench=i>=boardCount;
            pt.setStyle(android.graphics.Paint.Style.FILL);
            pt.setColor(bench?0xB33366FF:0xB3FF3333);
            cv.drawCircle(g[0],g[1],10,pt);
            pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(3);
            pt.setColor(0xFFFFFFFF);
            cv.drawCircle(g[0],g[1],10,pt);
        }
        // detected units + deltas
        StringBuilder deltas=new StringBuilder();
        if(det!=null){
            for(int[] u:det){
                pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(5);
                pt.setColor(0xFF33FF66);
                cv.drawCircle(u[0],u[1],26,pt);
                cv.drawLine(u[0]-34,u[1],u[0]+34,u[1],pt);
                cv.drawLine(u[0],u[1]-34,u[0],u[1]+34,pt);
                // nearest grid dot
                int bi=-1; double bd=1e9;
                for(int i=0;i<boardCount && i<grid.size();i++){
                    int[] g=grid.get(i);
                    double d=Math.hypot(g[0]-u[0], g[1]-u[1]);
                    if(d<bd){ bd=d; bi=i; }
                }
                if(bi>=0){
                    int[] g=grid.get(bi);
                    pt.setColor(0xFFFFD24A); pt.setStrokeWidth(3);
                    cv.drawLine(u[0],u[1],g[0],g[1],pt);
                    pt.setStyle(android.graphics.Paint.Style.FILL);
                    cv.drawText((int)bd+"px", (u[0]+g[0])/2f+8, (u[1]+g[1])/2f-8, pt);
                    deltas.append(" (").append(u[0]).append(",").append(u[1])
                          .append(")->dot").append(bi+1).append("=").append((int)bd).append("px");
                }
            }
        }
        // header
        pt.setStyle(android.graphics.Paint.Style.FILL);
        pt.setColor(0xCC000000); cv.drawRect(0,0,w,Math.max(46f,h*0.05f),pt);
        pt.setColor(0xFFFFD24A);
        cv.drawText("ALIGNMENT "+APP_VERSION+"  "+w+"x"+h
                +"  red=board dots  blue=bench  green=detected units  ("
                +(det==null?"no detection":det.size()+" detected")+")",
                16, Math.max(32f,h*0.035f), pt);
        addScanLog("align report: "+(det==null?0:det.size())+" detected"+deltas);

        // save PNG
        String name="tft-align-"+System.currentTimeMillis()+".png";
        try{
            java.io.OutputStream os;
            String where;
            if(Build.VERSION.SDK_INT>=29){
                android.content.ContentValues cvv=new android.content.ContentValues();
                cvv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,name);
                cvv.put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/png");
                cvv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TFTScryer");
                android.net.Uri uri=getContentResolver().insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cvv);
                os=getContentResolver().openOutputStream(uri);
                where="Pictures/TFTScryer/"+name;
            } else {
                java.io.File d=getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
                if(d!=null && !d.exists()) d.mkdirs();
                java.io.File f=new java.io.File(d,name);
                os=new java.io.FileOutputStream(f);
                where=f.getAbsolutePath();
            }
            bmp.compress(Bitmap.CompressFormat.PNG,100,os);
            os.close();
            final String msg="Alignment report saved: "+where;
            addScanLog(msg);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->
                Toast.makeText(this,Loc.t(msg+" — send this image", msg+" — 이 이미지를 보내 주세요"),Toast.LENGTH_LONG).show());
        }catch(Exception e){ addScanLog("ERR align save: "+e.getMessage()); }
        bmp.recycle();
    }

    // Grid-only dot preview: renders the calibrated 4x7+bench grid directly —
    // no screenshot, no detection. Used by the calibration flows (AUTO-CALIBRATE,
    // GRID NUDGE), where the smart-scan preview would hide exactly the thing
    // being verified — and its detection shot could even mark the calibration
    // toast itself as a unit (a marker once landed on the toast icon).
    private void showGridDots(String banner){
        hideProbeDots();
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int sw=dm.widthPixels, sh=dm.heightPixels;
        renderProbeDots(buildProbeGrid(sw,sh), autoTapBoardProbeCount, sw, sh, sw, sh, banner);
    }

    private void showProbeDots(){
        hideProbeDots();
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        final int sw=dm.widthPixels, sh=dm.heightPixels;
        // With Smart Scan on, SHOW DOTS previews what the scan ACTUALLY sees: take one
        // screenshot, detect units by their health bars, and draw a marker on each
        // real unit. This proves the scan finds your champs with no calibration. If
        // detection is unavailable or inconclusive, fall back to the calibrated grid.
        if(pool.getSmartScan() && Build.VERSION.SDK_INT>=31 && TFTAccessibilityService.instance!=null){
            final TFTAccessibilityService svc=TFTAccessibilityService.instance;
            try{
                // small delay so the just-closed panel is gone from the capture;
                // our own overlays are hidden so they can't cover units in the shot
                setOverlayShotHidden(true);
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->
                svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                    new AccessibilityService.TakeScreenshotCallback(){
                        @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                            setOverlayShotHidden(false);
                            try{
                                android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                                Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                                Bitmap bmp=hw.copy(Bitmap.Config.ARGB_8888,false);
                                hb.close(); hw.recycle();
                                final int bw=bmp.getWidth(), bh=bmp.getHeight();
                                java.util.List<int[]> grid=buildProbeGrid(bw,bh);
                                int gridBoardCount=autoTapBoardProbeCount;
                                java.util.List<int[]> detected=detectHealthBarUnits(bmp);
                                java.util.List<int[]> out; int bc;
                                if(detected!=null){
                                    java.util.List<int[]> bench=new java.util.ArrayList<>(
                                            grid.subList(gridBoardCount, grid.size()));
                                    bench=filterByDetail(bmp,bench);
                                    out=new java.util.ArrayList<>(detected); out.addAll(bench); bc=detected.size();
                                    addScanLog("show dots: "+detected.size()+" units detected by health bar");
                                    renderProbeDots(out, bc, bw, bh, sw, sh,
                                        "SMART SCAN · "+detected.size()+" units · "+lastSmartTier);
                                } else { out=grid; bc=gridBoardCount; addScanLog("show dots: using grid (no detection)");
                                    renderProbeDots(out, bc, bw, bh, sw, sh,
                                        "GRID FALLBACK · no health bars detected"); }
                                bmp.recycle();
                            }catch(Exception e){ addScanLog("show dots err: "+e.getMessage());
                                renderProbeDots(buildProbeGrid(sw,sh), autoTapBoardProbeCount, sw, sh, sw, sh,
                                    "GRID FALLBACK · preview error"); }
                        }
                        @Override public void onFailure(int errorCode){
                            setOverlayShotHidden(false);
                            renderProbeDots(buildProbeGrid(sw,sh), autoTapBoardProbeCount, sw, sh, sw, sh,
                                "GRID FALLBACK · screenshot failed ("+errorCode+")");
                        }
                    }), 300);
                return;
            }catch(Exception e){ /* fall through to grid */ }
        }
        renderProbeDots(buildProbeGrid(sw,sh), autoTapBoardProbeCount, sw, sh, sw, sh,
            pool.getSmartScan() ? "GRID · Smart Scan needs Accessibility" : "GRID · Smart Scan is OFF");
    }

    // Draws probe markers over the screen. Board points are red, bench points blue.
    // A status banner at the top shows whether these are Smart-Scan-detected units or
    // the calibrated grid fallback, plus a count — so a screenshot of SHOW DOTS tells
    // us exactly what the scan sees. (bmpW/bmpH are the coordinate space the points
    // were computed in; sw/sh is the overlay window size — they match in practice.)
    @SuppressWarnings("deprecation")
    private void renderProbeDots(final java.util.List<int[]> probes, final int boardCount,
                                 final int bmpW, final int bmpH, final int sw, final int sh){
        renderProbeDots(probes, boardCount, bmpW, bmpH, sw, sh, "");
    }
    @SuppressWarnings("deprecation")
    private void renderProbeDots(final java.util.List<int[]> probes, final int boardCount,
                                 final int bmpW, final int bmpH, final int sw, final int sh,
                                 final String status){
        // Size the dots to the closest pair of board points so neighbours never overlap,
        // capped at 28px. Works for both the perspective grid and irregular detected
        // unit positions: a plain nearest-neighbour scan over the board points.
        float minGap=Float.MAX_VALUE;
        for(int i=0;i<boardCount;i++){
            int[] p=probes.get(i);
            for(int j=i+1;j<boardCount;j++){
                int[] q=probes.get(j);
                float d=(float)Math.hypot(q[0]-p[0],q[1]-p[1]);
                if(d>1 && d<minGap) minGap=d;
            }
        }
        final float dotR = (minGap==Float.MAX_VALUE) ? 28f : Math.max(10f, Math.min(28f, minGap*0.42f));
        final float txtSize = Math.max(11f, dotR*0.72f);

        android.view.View dots=new android.view.View(this){
            @Override protected void onDraw(android.graphics.Canvas canvas){
                android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                for(int i=0;i<probes.size();i++){
                    int[] pt=probes.get(i);
                    boolean bench=(i>=boardCount);
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    paint.setColor(bench?0x880044FF:0x88FF2200);
                    canvas.drawCircle(pt[0],pt[1],dotR,paint);
                    paint.setStyle(android.graphics.Paint.Style.STROKE);
                    paint.setStrokeWidth(3);
                    paint.setColor(0xCCFFFFFF);
                    canvas.drawCircle(pt[0],pt[1],dotR,paint);
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    paint.setColor(0xFFFFFFFF);
                    paint.setTextSize(txtSize);
                    paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    canvas.drawText(String.valueOf(i+1),pt[0],pt[1]+txtSize*0.35f,paint);
                }
                if(status!=null && !status.isEmpty()){
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    paint.setColor(0xCC000000);
                    float bh2=Math.max(48f, sh*0.06f);
                    canvas.drawRect(0,0,sw,bh2,paint);
                    paint.setColor(0xFFFFD24A);
                    paint.setTextSize(Math.max(22f, sh*0.028f));
                    paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    canvas.drawText(status, sw/2f, bh2*0.62f, paint);
                }
            }
        };
        dots.setLayerType(android.view.View.LAYER_TYPE_SOFTWARE,null);

        WindowManager.LayoutParams dlp=new WindowManager.LayoutParams(
            sw,sh,0,0,
            Build.VERSION.SDK_INT>=26
                ?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                :WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                |WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        dlp.gravity=Gravity.TOP|Gravity.LEFT;
        probeDotsView=dots;
        try{ wm.addView(probeDotsView,dlp); }catch(Exception e){ probeDotsView=null; return; }
        probeDotsHandler.postDelayed(new Runnable(){ public void run(){ hideProbeDots(); }},5000);
    }

    private void hideProbeDots(){
        probeDotsHandler.removeCallbacksAndMessages(null);
        if(probeDotsView!=null){
            try{ wm.removeView(probeDotsView); }catch(Exception e){}
            probeDotsView=null;
        }
    }

    // ---- dev: scan from a saved image (no TFT needed) ----

    /** Called by ImageScanActivity with a decoded screenshot. Returns false if the
     *  overlay isn't running. Takes ownership of bmp (recycles it when done). */
    static boolean scanFromImage(final Bitmap bmp){
        final OverlayService s=_instance;
        if(s==null) return false;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.runImageScan(bmp));
        return true;
    }

    private void runImageScan(final Bitmap img){
        closePanel();
        hideImageScan();
        // OCR recycles the bitmap it's given, so feed it a copy and keep `img` for
        // health-bar detection and for drawing the result.
        Bitmap ocrCopy;
        try{ ocrCopy=img.copy(Bitmap.Config.ARGB_8888,false); }
        catch(Exception e){ ocrCopy=null; }
        final int bw=img.getWidth(), bh=img.getHeight();
        addScanLog("=== SCAN FROM IMAGE "+bw+"x"+bh+" ===");
        final ScreenScanner.ScanResult[] ocr={null};
        Runnable finish=()->{
            java.util.List<int[]> detected=null;
            try{ detected=detectHealthBarUnits(img); }catch(Exception e){ addScanLog("health-bar detect failed: "+e); }
            java.util.List<int[]> grid=buildProbeGrid(bw,bh);
            java.util.List<int[]> probes; int boardCount;
            if(detected!=null && !detected.isEmpty()){
                probes=new java.util.ArrayList<>(detected); boardCount=detected.size();
            } else {
                probes=grid; boardCount=autoTapBoardProbeCount;
            }
            String summary=imageScanSummary(ocr[0], detected, probes.size()-boardCount, bw, bh);
            renderImageScan(img, probes, boardCount, summary);
        };
        if(ocrCopy==null){ finish.run(); return; }
        new ScreenScanner(this,null).scanBitmap(ocrCopy, new ScreenScanner.ScanCallback(){
            public void onResult(ScreenScanner.ScanResult r){ ocr[0]=r; finish.run(); }
            public void onError(String msg){ addScanLog("image OCR err: "+msg); finish.run(); }
        }, ScreenScanner.MODE_FULL);
    }

    private String imageScanSummary(ScreenScanner.ScanResult r, java.util.List<int[]> detected,
                                    int benchProbes, int bw, int bh){
        StringBuilder sb=new StringBuilder();
        if(r!=null){
            sb.append("gold ").append(r.gold<0?"?":r.gold)
              .append("  lvl ").append(r.level<0?"?":r.level);
            if(r.xpNeed>0) sb.append("  xp ").append(r.xpCur).append("/").append(r.xpNeed);
            if(!r.stageRound.isEmpty()) sb.append("  ").append(r.stageRound);
            if(!r.shopChampions.isEmpty()) sb.append("\nshop: ").append(android.text.TextUtils.join(", ", r.shopChampions));
            if(!r.benchChampions.isEmpty()) sb.append("\nbench: ").append(android.text.TextUtils.join(", ", r.benchChampions));
            if(!r.augments.isEmpty()) sb.append("\naugs: ").append(android.text.TextUtils.join(", ", r.augments));
        } else sb.append("OCR failed");
        int units=detected==null?0:detected.size();
        sb.append("\nhealth-bar units: ").append(units)
          .append(units>0?(" (red dots)"):(" — using grid fallback"));
        addScanLog("image scan: "+sb.toString().replace("\n"," · "));
        return sb.toString();
    }

    // Draws the chosen image scaled-to-fit with the detected probe dots on top, plus
    // a result banner. Tap anywhere to dismiss. This makes both the OCR and the grid
    // verifiable against a real screenshot with no game running.
    @SuppressWarnings("deprecation")
    private void renderImageScan(final Bitmap img, final java.util.List<int[]> probes,
                                 final int boardCount, final String summary){
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        final int sw=dm.widthPixels, sh=dm.heightPixels;
        final float scale=Math.min((float)sw/img.getWidth(), (float)sh/img.getHeight());
        final float dispW=img.getWidth()*scale, dispH=img.getHeight()*scale;
        final float offX=(sw-dispW)/2f, offY=(sh-dispH)/2f;

        imageScanBmp=img;
        android.view.View v=new android.view.View(this){
            @Override protected void onDraw(android.graphics.Canvas c){
                android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                c.drawColor(0xFF000000);
                if(!img.isRecycled())
                    c.drawBitmap(img, null, new android.graphics.RectF(offX,offY,offX+dispW,offY+dispH), p);
                float r=Math.max(6f, dispW/60f);
                for(int i=0;i<probes.size();i++){
                    int[] pt=probes.get(i);
                    float x=offX+pt[0]*scale, y=offY+pt[1]*scale;
                    boolean bench=(i>=boardCount);
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    p.setColor(bench?0x880044FF:0x88FF2200);
                    c.drawCircle(x,y,r,p);
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeWidth(2); p.setColor(0xCCFFFFFF);
                    c.drawCircle(x,y,r,p);
                }
                // result banner (multi-line) along the bottom
                String[] lines=summary.split("\n");
                p.setTextSize(Math.max(20f, sh*0.022f));
                float lh=p.getTextSize()*1.35f;
                float boxH=lh*(lines.length+1)+16;
                p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(0xE6000000);
                c.drawRect(0, sh-boxH, sw, sh, p);
                p.setColor(0xFFFFD24A);
                float ty=sh-boxH+lh;
                for(String ln:lines){ c.drawText(ln, 16, ty, p); ty+=lh; }
                p.setColor(0xFF8A7A75); p.setTextSize(Math.max(16f, sh*0.016f));
                c.drawText("tap to close", 16, sh-10, p);
            }
        };
        v.setLayerType(android.view.View.LAYER_TYPE_SOFTWARE,null);
        v.setOnClickListener(view->hideImageScan());

        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
            sw,sh,0,0,
            Build.VERSION.SDK_INT>=26
                ?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                :WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        imageScanView=v;
        try{ wm.addView(imageScanView,lp); }
        catch(Exception e){ imageScanView=null; if(!img.isRecycled()) img.recycle(); imageScanBmp=null; }
    }

    private void hideImageScan(){
        if(imageScanView!=null){
            try{ wm.removeView(imageScanView); }catch(Exception e){}
            imageScanView=null;
        }
        if(imageScanBmp!=null){
            if(!imageScanBmp.isRecycled()) imageScanBmp.recycle();
            imageScanBmp=null;
        }
    }

    // ---- screen scanning ----

    private void triggerScan(){
        showList(false);   // its champion names would be read as shop or bench cards
        listBack.removeCallbacksAndMessages(null);
        listBack.postDelayed(new Runnable(){ public void run(){ if(!huntMode && !autoScanPending) showList(true); }}, 6000);
        // Close panel first so TFT is visible when the screenshot runs.
        // 350ms is enough for WindowManager to remove the view before the capture.
        closePanel();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){ public void run(){
            if(Build.VERSION.SDK_INT >= 31 && TFTAccessibilityService.instance != null){
                triggerScanAccessibility();
            } else {
                Intent si=new Intent(OverlayService.this,ScanPermActivity.class);
                si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(si);
            }
        }}, 350);
    }

    @SuppressWarnings("NewApi")
    private void triggerScanAccessibility(){
        addScanLog("triggerScan: accessibility path (no app switch)");
        TFTAccessibilityService svc = TFTAccessibilityService.instance;
        if(svc == null){ // race: service disconnected between check and call
            closePanel();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{
                Intent si=new Intent(OverlayService.this,ScanPermActivity.class);
                si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(si);
            },150);
            return;
        }
        svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
            new AccessibilityService.TakeScreenshotCallback(){
                @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                    addScanLog("screenshot ok, running OCR");
                    try {
                        android.hardware.HardwareBuffer hb = result.getHardwareBuffer();
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, null);
                        hb.close();
                        Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
                        hw.recycle();
                        new ScreenScanner(OverlayService.this, null).scanBitmap(bmp,
                            new ScreenScanner.ScanCallback(){
                                public void onResult(ScreenScanner.ScanResult r){ applyScanResult(r); }
                                public void onError(String msg){
                                    lastScanStatus="✗ "+msg;
                                    android.widget.Toast.makeText(OverlayService.this,"✗ "+msg,android.widget.Toast.LENGTH_SHORT).show();
                                    mode=4; showPanel();
                                }
                            });
                    } catch(Exception e){
                        addScanLog("ERR accessibility scan: "+e.getMessage());
                        lastScanStatus="✗ "+e.getMessage();
                        mode=4; showPanel();
                    }
                }
                @Override public void onFailure(int errorCode){
                    addScanLog("ERR screenshot failed: "+errorCode);
                    lastScanStatus="✗ screenshot failed ("+errorCode+")";
                    android.widget.Toast.makeText(OverlayService.this,Loc.t("✗ screenshot failed","✗ 스크린샷 실패"),android.widget.Toast.LENGTH_SHORT).show();
                    mode=4; showPanel();
                }
            });
    }

    private void applyScanResult(ScreenScanner.ScanResult r){
        showList(true);
        fastScan.applyScanGold(r.gold);
        if(r.level>=0){ level=r.level; pool.setLevel(r.level); }
        if(!r.stageRound.isEmpty()) pool.setStageRound(r.stageRound);
        if(r.xpNeed>0) pool.setXp(r.xpCur, r.xpNeed);
        // scanned augments are mine — remember them for the AUGMENTS tab
        for(String a : r.augments) pool.addMyAugment(a);
        // Report shop champions in status but don't auto-mark them —
        // seeing a unit in the shop doesn't mean it was bought from the pool.
        // The debug log shows which names were detected so the user can verify.
        if(!r.shopChampions.isEmpty()){
            addScanLog("shop champs found: "+r.shopChampions.toString());
        }
        // bench scan auto-fills the junk counters (bench units thin the pool);
        // the ODDS-tab steppers stay available to correct it
        if(!r.benchChampions.isEmpty()){
            addScanLog("bench champs: "+r.benchChampions.toString());
            int[] perCost=new int[SetData.CHAMPS.length];
            for(String b : r.benchChampions){ int c=Pool.costOf(b); if(c>=1&&c<perCost.length) perCost[c]++; }
            for(int c=1;c<perCost.length;c++) if(perCost[c]>0) pool.setJunk(c, perCost[c]);
        }
        // new-game heuristic: a scan showing level 2-4 while the pool still has
        // lots of tracked copies almost certainly means the last game ended
        if(r.level>=2 && r.level<=4 && !pool.isEmpty()) newGameHint=true;
        lastScanStatus="✓ "+r.status;
        Toast.makeText(this,"✓ "+r.status,Toast.LENGTH_SHORT).show();
        refreshHud();
        // smart landing: drop the user on GOLD (mode 3) where the freshly-scanned
        // gold/level/income is shown, instead of SETUP. Off → keep SETUP (mode 4).
        mode = pool.getSmartLanding() ? 3 : 4;
        showPanel();
    }

    @SuppressWarnings("NewApi")
    // Another scan or the hunt is already injecting taps — starting a second
    // flow would make both fight over taps and read each other's popups.
    private boolean scanBusy(){
        if(!(autoScanPending||huntMode)) return false;
        Toast.makeText(this,Loc.t("Scan already running","이미 스캔이 실행 중입니다"),Toast.LENGTH_SHORT).show();
        return true;
    }

    private void startAutoTapScan(){
        if(scanBusy()) return;
        if(Build.VERSION.SDK_INT<31||TFTAccessibilityService.instance==null){
            Toast.makeText(this,accErrorMsg(),Toast.LENGTH_LONG).show();
            return;
        }
        autoScanPending=true;
        autoScanGeneration++;
        autoScanResults=new java.util.ArrayList<>();
        autoScanGold=-1;
        autoScanLevel=-1;
        autoScanXpCur=-1; autoScanXpNeed=-1; autoScanStage="";
        autoTapIndex=0;
        autoTapConsecutiveMisses=0;
        autoTapBoardProbeCount=0;
        autoTapProbes=new java.util.ArrayList<>();
        autoTapSkip=new java.util.HashSet<>();
        autoTapSmartBoard=false; autoTapSwitchedToGrid=false; autoTapNudgeStage=0;
        autoTapHits=0; autoScanVisualCount=0;
        autoTapFallbackBoard=null; autoTapBenchProbes=new java.util.ArrayList<>();
        autoScanStartMs=android.os.SystemClock.uptimeMillis();
        closePanel();
        showList(false);
        teardownStrayOverlays();
        showStopButton(Loc.t("Stop scan","스캔 멈추기"));
        
        addScanLog("auto-tap: starting, getting screen size");
        final TFTAccessibilityService svc=TFTAccessibilityService.instance;
        // hide our overlays for the detection shot — the STOP pill or sigil parked
        // over the board would blank out the health bars underneath it
        setOverlayShotHidden(true);
        boardHandler.postDelayed(new Runnable(){ public void run(){
        try{
            lastShotMs=android.os.SystemClock.uptimeMillis();
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback(){
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                        setOverlayShotHidden(false);
                        Bitmap goldTmp=null; // visible to catch so an early failure can recycle it
                        try{
                            android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                            Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                            final int sw=hw.getWidth(), sh=hw.getHeight();
                            goldTmp=hw.copy(Bitmap.Config.ARGB_8888,false);
                            final Bitmap goldLvlBmp=goldTmp;
                            hb.close();
                            java.util.List<int[]> grid=buildProbeGrid(sw,sh);
                            hw.recycle();
                            autoTapScreenH=sh;
                            int gridBoardCount=autoTapBoardProbeCount;
                            // Occupancy-filtered grid computed UP FRONT (one cheap variance
                            // pass on the screenshot we already have) so the scan can swap
                            // to it mid-run if the smart positions turn out to be wrong.
                            java.util.List<int[]> filteredGrid=filterOccupiedProbes(goldLvlBmp,grid,gridBoardCount);
                            int filteredBoardCount=autoTapBoardProbeCount;
                            // Smart Scan: find units by their health bars and tap the exact
                            // unit position. The calibrated grid is the fallback if detection
                            // is inconclusive. The bench keeps the grid (bench units have no
                            // health bar to detect) and is filtered for occupancy.
                            java.util.List<int[]> detected = pool.getSmartScan()
                                    ? detectHealthBarUnits(goldLvlBmp) : null;
                            if(detected!=null){
                                java.util.List<int[]> bench=new java.util.ArrayList<>(
                                        filteredGrid.subList(filteredBoardCount, filteredGrid.size()));
                                // Instant Visual ID: units whose board sprite was learned in
                                // an earlier scan are recorded straight from this screenshot
                                // and removed from the tap list. New/unknown units get tapped
                                // and their sprite is learned for next time.
                                java.util.List<int[]> toTap = pool.getVisualId()
                                        ? visualIdPass(goldLvlBmp, detected) : detected;
                                autoTapSmartBoard=true;
                                autoTapFallbackBoard=new java.util.ArrayList<>(
                                        filteredGrid.subList(0, filteredBoardCount));
                                autoTapBenchProbes=bench;
                                autoTapProbes=new java.util.ArrayList<>(toTap);
                                autoTapProbes.addAll(bench);
                                autoTapBoardProbeCount=toTap.size();
                                addScanLog("auto-tap: "+detected.size()+" units (health bar), "
                                        +autoScanVisualCount+" visual, "+toTap.size()+" to tap + "
                                        +bench.size()+" bench "+sw+"x"+sh);
                            } else {
                                autoTapProbes=filteredGrid;
                                autoTapBoardProbeCount=filteredBoardCount;
                                addScanLog("auto-tap: "+autoTapProbes.size()+" grid probes "+sw+"x"+sh);
                            }
                            runNote("0/"+autoTapProbes.size());
                            // one-time full-screen OCR pass to grab gold + level before the
                            // tapping starts — these corners are only readable on the board
                            // view (not in the per-probe popup crop), so capture them up front
                            new ScreenScanner(OverlayService.this,null).scanBitmap(goldLvlBmp,
                                new ScreenScanner.ScanCallback(){
                                    public void onResult(ScreenScanner.ScanResult r){
                                        autoScanGold=r.gold;
                                        autoScanLevel=r.level;
                                        autoScanXpCur=r.xpCur; autoScanXpNeed=r.xpNeed;
                                        autoScanStage=r.stageRound;
                                        addScanLog("auto-tap: gold="+r.gold+" level="+r.level
                                                +(r.xpNeed>0?(" xp="+r.xpCur+"/"+r.xpNeed):"")
                                                +(r.stageRound.isEmpty()?"":(" stage "+r.stageRound)));
                                        autoTapNextProbe();
                                    }
                                    public void onError(String msg){
                                        addScanLog("auto-tap gold/level OCR err: "+msg);
                                        autoTapNextProbe();
                                    }
                                }, ScreenScanner.MODE_FULL);
                        }catch(Exception e){
                            // scanBitmap never registered, so recycle the copy ourselves
                            if(goldTmp!=null) goldTmp.recycle();
                            autoScanInitFailed("ERR auto-tap init: "+e.getMessage());
                        }
                    }
                    @Override public void onFailure(int errorCode){ autoScanInitFailed("ERR auto-tap init shot: "+errorCode); }
                });
        }catch(Exception e){ autoScanInitFailed("ERR startAutoTapScan: "+e.getMessage()); }
        }}, 120);
    }

    @SuppressWarnings("NewApi")
    // A scan that fails before its first probe: undo every bit of start-up state.
    private void autoScanInitFailed(String msg){
        showList(true);
        setOverlayShotHidden(false);
        autoScanPending=false;
        hideStopButton();
        addScanLog(msg);
        mode=0; showPanel();
    }

    private java.util.List<int[]> buildProbeGrid(int w, int h){
        java.util.List<int[]> pts=new java.util.ArrayList<>();
        boolean portrait = h > w;
        int top, bot, topLeft, topRight, botLeft, botRight, benchY;
        if (portrait) {
            top      = h * pool.getPortraitBoardTopPct()      / 100;
            bot      = h * pool.getPortraitBoardBotPct()      / 100;
            topLeft  = w * pool.getPortraitBoardTopLeftPct()  / 100;
            topRight = w * pool.getPortraitBoardTopRightPct() / 100;
            botLeft  = w * pool.getPortraitBoardBotLeftPct()  / 100;
            botRight = w * pool.getPortraitBoardBotRightPct() / 100;
            benchY   = h * pool.getPortraitBenchYPct()        / 100;
        } else {
            benchY   = h * pool.getBenchYPct()        / 100;
            if(pool.hasLandscapeGridCal()){
                top      = Math.round(h * pool.getBoardTopPctF() / 100f);
                bot      = Math.round(h * pool.getBoardBotPctF() / 100f);
                topLeft  = Math.round(w * pool.getBoardTopLeftPctF()  / 100f);
                topRight = Math.round(w * pool.getBoardTopRightPctF() / 100f);
                botLeft  = Math.round(w * pool.getBoardBotLeftPctF()  / 100f);
                botRight = Math.round(w * pool.getBoardBotRightPctF() / 100f);
            } else {
                // No calibration: standard board position, measured from the drawn
                // hex mesh (see HexGrid.standardAnchors) — height-fit, so it lands
                // on the board on any device with no manual calibration.
                float[] a=HexGrid.standardAnchors(w,h);
                topLeft=Math.round(a[0]); topRight=Math.round(a[1]); top=Math.round(a[2]);
                botLeft=Math.round(a[3]); botRight=Math.round(a[4]); bot=Math.round(a[5]);
            }
        }
        // Repair swapped calibration saved by older versions (front row tapped before
        // the back row): the back-row Y would sit below the front-row Y and the
        // perspective fractions below would run backwards, bunching rows at the front.
        if(top > bot){
            int t=top; top=bot; bot=t;
            t=topLeft;  topLeft=botLeft;   botLeft=t;
            t=topRight; topRight=botRight; botRight=t;
        }
        // Hex centers come from the projection model (HexGrid): honeycomb stagger
        // (alternate rows offset half a pitch left — a column-aligned grid misses
        // two of the four rows by half a hex), pitch linear in screen Y, and
        // middle-row spacing derived projectively from the anchors when no
        // explicit spacing was saved (rowF < 0 = auto).
        //   topLeft/topRight  = measured centers of column 0 / column 6, BACK row
        //   botLeft/botRight  = measured centers of column 0 / column 6, FRONT row
        //   top = back-row hex-center Y   ·   bot = front-row hex-center Y
        float f1raw = portrait ? pool.getPortraitRowF1Pct() : pool.getRowF1PctF();
        float f2raw = portrait ? pool.getPortraitRowF2Pct() : pool.getRowF2PctF();
        float[][][] hexes = HexGrid.player(topLeft, topRight, top, botLeft, botRight, bot,
                f1raw < 0 ? -1f : f1raw / 100f, f2raw < 0 ? -1f : f2raw / 100f);
        int cols=7;
        int frontWidth = botRight - botLeft;
        int[] btnLoc=new int[2]; int btnW=0,btnH=0;
        if(button!=null && button.getVisibility()==View.VISIBLE){ button.getLocationOnScreen(btnLoc); btnW=button.getWidth(); btnH=button.getHeight(); }
        for(int row=3;row>=0;row--){
            for(int col=0;col<cols;col++){
                int cx=(int)hexes[row][col][0], cy=(int)hexes[row][col][1];
                if(btnW>0&&cx>=btnLoc[0]-30&&cx<=btnLoc[0]+btnW+30
                          &&cy>=btnLoc[1]-30&&cy<=btnLoc[1]+btnH+30) continue;
                pts.add(new int[]{cx,cy});
            }
        }
        autoTapBoardProbeCount=pts.size();
        int benchCols=9;
        // Bench span: an explicit left/right saved by ADJUST GRID wins. Otherwise fall
        // back to deriving it from the board's front row: botLeft/botRight are the
        // measured CENTERS of the front row's outer hexes, so nudge outward by half a
        // hex-gap on each side to approximate the bench's true span before spreading 9 slots.
        int benchLeft, benchRight;
        int savedBenchL = portrait ? pool.getPortraitBenchLeftPct()  : pool.getBenchLeftPct();
        int savedBenchR = portrait ? pool.getPortraitBenchRightPct() : pool.getBenchRightPct();
        if(savedBenchL>=0 && savedBenchR>savedBenchL){
            benchLeft  = w * savedBenchL / 100;
            benchRight = w * savedBenchR / 100;
        } else if(!portrait){
            // measured standard bench (HexGrid.standardBench): 9 slots centered on
            // the screen, pitch 0.141xH. The old front-row derivation was ~200px
            // off at the outer slots — bench taps missed in every arena.
            float[] bs=HexGrid.standardBench(w,h);
            benchLeft  = Math.round(bs[0]);
            benchRight = Math.round(bs[1]);
            benchY     = Math.round(bs[2]);
        } else {
            int benchHalfGap = frontWidth / 12;
            benchLeft  = botLeft  - benchHalfGap;
            benchRight = botRight + benchHalfGap;
        }
        for(int col=0;col<benchCols;col++){
            int cx=benchLeft+(int)((col+0.5f)*(benchRight-benchLeft)/benchCols);
            if(btnW>0&&cx>=btnLoc[0]-30&&cx<=btnLoc[0]+btnW+30
                      &&benchY>=btnLoc[1]-30&&benchY<=btnLoc[1]+btnH+30) continue;
            pts.add(new int[]{cx,benchY});
        }
        return pts;
    }

    // Decide which board hexes and bench slots actually have a unit on them, from one
    // clean board screenshot, so the auto-tap only visits occupied probes. A champion
    // sprite has a health bar and lots of detail; an empty hex or slot is flat ground.
    // We score each probe by luminance variance and keep those clearly above the baseline.
    //
    // Bias is deliberately toward KEEPING probes: a false keep wastes ~1 second, but a
    // false skip would miss a real unit. If board results look implausible the board
    // falls back to tapping every hex (old thorough behaviour). Bench is always filtered
    // — the few extra misses saved matter when scanning 9 bench slots at 1s/slot.
    private java.util.List<int[]> filterOccupiedProbes(Bitmap bmp, java.util.List<int[]> probes, int boardCount){
        try{
            if(boardCount<=0 || probes.size()<boardCount) return probes;
            int w=bmp.getWidth(), h=bmp.getHeight();
            int boxR=Math.max(10, Math.min(w,h)/45);
            int total=probes.size();

            float[] metric=new float[total];
            for(int i=0;i<total;i++){
                int[] p=probes.get(i);
                metric[i]=hexDetail(bmp,p[0],p[1],boxR,w,h);
            }

            // Board filtering
            float[] boardMetric=java.util.Arrays.copyOf(metric, boardCount);
            float[] boardSorted=boardMetric.clone();
            java.util.Arrays.sort(boardSorted);
            float boardMedian=boardSorted[boardCount/2];
            float boardThresh=boardMedian*1.12f+1f;
            java.util.List<int[]> out=new java.util.ArrayList<>();
            int keptBoard=0;
            for(int i=0;i<boardCount;i++){
                if(metric[i]>=boardThresh){ out.add(probes.get(i)); keptBoard++; }
            }
            if(keptBoard==0 || keptBoard>boardCount*4/5){
                addScanLog("occupancy: board inconclusive (kept "+keptBoard+"/"+boardCount+"), tapping all board hexes");
                for(int i=0;i<boardCount;i++) if(!out.contains(probes.get(i))) out.add(0,probes.get(i));
                // rebuild properly — fall back by keeping all board probes
                out.clear(); for(int i=0;i<boardCount;i++) out.add(probes.get(i)); keptBoard=boardCount;
            }
            addScanLog("occupancy: "+keptBoard+"/"+boardCount+" board probes occupied");
            autoTapBoardProbeCount=keptBoard;

            // Bench filtering — same approach, independent threshold
            int benchCount=total-boardCount;
            if(benchCount>0){
                float[] benchMetric=java.util.Arrays.copyOfRange(metric, boardCount, total);
                float[] benchSorted=benchMetric.clone();
                java.util.Arrays.sort(benchSorted);
                float benchMedian=benchSorted[benchCount/2];
                float benchThresh=benchMedian*1.12f+1f;
                int keptBench=0;
                for(int i=0;i<benchCount;i++){
                    if(benchMetric[i]>=benchThresh){ out.add(probes.get(boardCount+i)); keptBench++; }
                }
                addScanLog("occupancy: "+keptBench+"/"+benchCount+" bench slots occupied");
            }
            return out;
        }catch(Exception e){
            addScanLog("occupancy err: "+e.getMessage()+", tapping all");
            return probes;
        }
    }

    // Standard deviation of luminance in a box around (cx,cy) — a cheap "how much detail
    // is here" score. High for champion sprites, low for empty hex ground.
    private float hexDetail(Bitmap bmp, int cx, int cy, int r, int w, int h){
        int x0=Math.max(0,cx-r), x1=Math.min(w,cx+r);
        int y0=Math.max(0,cy-r), y1=Math.min(h,cy+r);
        if(x1<=x0 || y1<=y0) return 0f;
        int bw=x1-x0, bh=y1-y0;
        int[] px=new int[bw*bh];
        bmp.getPixels(px,0,bw,x0,y0,bw,bh);
        double sum=0,sumSq=0; int n=px.length;
        for(int c:px){
            int lum=((c>>16&0xFF)*30+(c>>8&0xFF)*59+(c&0xFF)*11)/100;
            sum+=lum; sumSq+=(double)lum*lum;
        }
        double mean=sum/n;
        double var=sumSq/n-mean*mean;
        return (float)Math.sqrt(Math.max(0,var));
    }

    // ---- Smart Scan: find units directly from their health bars ----
    //
    // Every unit on the board carries a health bar above it: a bright green
    // horizontal bar for your own units, a red one for an enemy's during combat.
    // Empty hexes and the board floor have no such bar. We scan a FIXED board
    // region of one clean screenshot for those bars, cluster the matching pixels
    // into units, and return the exact tap point under each bar. No calibration is
    // used at all — the region bounds below are fixed percentages of the screen.
    // Returns null when the result looks implausible so the caller can fall back
    // to the calibrated grid.
    // Human-readable note about how the last detection succeeded ("strict colors",
    // "relaxed colors") — shown in the SHOW DOTS banner and the debug log.
    private String lastSmartTier = "";

    private java.util.List<int[]> detectHealthBarUnits(Bitmap bmp){
        try{
            int w=bmp.getWidth(), h=bmp.getHeight();
            boolean portrait = h > w;
            // FIXED board-region bounds — no calibration needed. The TFT Mobile board
            // is a 4x7 hex grid drawn in perspective in the lower-centre of the screen.
            // These generous percentage bounds cover the whole play area across phone aspect
            // ratios, while excluding the top augment/HUD bar and the bottom shop bar
            // so we don't read their text/icons as health bars. Detection finds the
            // actual units inside this region, so exact placement never matters.
            int zoneTop, zoneBot, leftExtreme, rightExtreme;
            if(portrait){
                // portrait: the board sits higher and is taller on screen
                zoneTop      = h * 18 / 100;
                zoneBot      = h * 68 / 100;
                leftExtreme  = w *  3 / 100;
                rightExtreme = w * 97 / 100;
            } else {
                // Landscape own board: zone derived from the measured board anchors
                // (HexGrid.standardAnchors) — bars float ~11-13%H above their hex
                // row, so the zone runs from just above the back row's bars to just
                // above the front row's units, padded one hex pitch sideways. The
                // old fixed 27-76% / 5-93% zone included the left-cliff foliage and
                // the enemy half: leaf-green bands were accepted as "units" (a
                // marker once rendered on the trees at 13%W).
                float[] a = HexGrid.standardAnchors(w, h);
                zoneTop      = Math.round(a[2] - 0.14f * h);   // back-row bars
                zoneBot      = Math.round(a[5] - 0.05f * h);   // front-row bars
                leftExtreme  = Math.round(a[0] - 0.15f * h);   // back col0 − ~1 pitch
                rightExtreme = Math.round(a[4] + 0.15f * h);   // front col6 + ~1 pitch
            }
            zoneTop = Math.max(0, zoneTop);
            zoneBot = Math.min(h, zoneBot);
            leftExtreme  = Math.max(0, leftExtreme);
            rightExtreme = Math.min(w, rightExtreme);
            int zw=rightExtreme-leftExtreme, zh=zoneBot-zoneTop;
            if(zw<10 || zh<10) return null;

            // floating button bbox, to ignore its sigil
            int[] btnLoc=new int[2]; int btnW=0,btnH=0;
            if(button!=null && button.getVisibility()==View.VISIBLE){ button.getLocationOnScreen(btnLoc); btnW=button.getWidth(); btnH=button.getHeight(); }

            int[] px=new int[zw*zh];
            bmp.getPixels(px,0,zw,leftExtreme,zoneTop,zw,zh);

            // Two color tiers. RATIO rules instead of absolute channel differences:
            // g >= 1.8*r is true for a health-bar green whether the screen renders
            // it bright or dim, while absolute thresholds break whenever a device's
            // brightness/color profile shifts the values. Tier 2 (standard) accepts
            // a wider brightness range and is a strict superset of tier 1 — so it
            // is tried FIRST: on a normal screen it finds every bar. Only when it
            // is noisy (more hits than a board can hold, meaning this arena has
            // colors that fool the relaxed rule) does tier 1 re-run with vivid-only
            // thresholds. Arena foliage (olive/yellow greens, where red is more
            // than ~60% of green) fails the ratio test at both tiers, and anything
            // that slips through must still survive the structural checks below.
            java.util.List<int[]> units = detectBarsAtTier(px, zw, zh, w, h, 2,
                    leftExtreme, zoneTop, btnLoc, btnW, btnH);
            if(units == null){
                addScanLog("smart: no health bars found, using grid");
                return null; // tier 1 is a subset of tier 2 — nothing to gain by trying it
            }
            if(units.size() <= 13){
                lastSmartTier = "standard colors";
                addScanLog("smart: "+units.size()+" units by health bar ("+lastSmartTier+")");
                return units;
            }
            int relaxedCount = units.size();
            units = detectBarsAtTier(px, zw, zh, w, h, 1,
                    leftExtreme, zoneTop, btnLoc, btnW, btnH);
            if(units != null && units.size() <= 13){
                lastSmartTier = "strict colors";
                addScanLog("smart: standard tier noisy ("+relaxedCount+"), strict tier gave "
                        +units.size()+" units");
                return units;
            }
            addScanLog("smart: detection too noisy ("+relaxedCount+" standard"
                    +(units!=null?", "+units.size()+" strict":"")+"), using grid");
            return null;
        }catch(Exception e){
            addScanLog("smart err: "+e.getMessage()+", using grid");
            return null;
        }
    }

    // True if the pixel reads as health-bar fill at the given tier.
    private static boolean barPixel(int c, int tier){
        int r=(c>>16)&0xFF, g=(c>>8)&0xFF, b=c&0xFF;
        // ally green bar: green strongly dominant. Foliage greens have r at
        // 60-80% of g and fail the ratio; bar greens have r under ~50% of g.
        return tier==1 ? (g>=150 && g*5>=r*9 && g*5>=b*8)       // g ≥ 1.8r, 1.6b
                       : (g>=115 && g*5>=r*8 && g*5>=b*7);      // g ≥ 1.6r, 1.4b
    }

    // One full detection pass at a single color tier: scanline runs -> clusters ->
    // structural validation -> tap points. Returns null when no unit survives.
    private java.util.List<int[]> detectBarsAtTier(int[] px, int zw, int zh, int w, int h,
                                                   int tier,
                                                   int zoneLeft, int zoneTop,
                                                   int[] btnLoc, int btnW, int btnH){
        // Bar size scales with screen HEIGHT (the board is height-fit), not width:
        // on a wide 20:9 screen 2%W was 54px while a small unit's bar has only
        // ~50px of fill — every short bar was rejected (a small unit's bar was missed).
        int minLen=Math.max(6, h*35/1000);        // a bar is at least ~3.5% of screen height wide
        int maxLen=Math.max(minLen+4, h*20/100);  // and at most ~20% of height
        // Runs tolerate up to 2 non-matching pixels in a row, so the thin tick
        // marks and star icons drawn over the bar don't split one bar into two
        // short segments that both fail the minimum-length check.
        final int GAP_TOL=2;
        // each segment: {screenY, screenCx, len}
        java.util.List<int[]> segs=new java.util.ArrayList<>();
        for(int ry=0; ry<zh; ry+=2){
            int base=ry*zw; int runStart=-1, lastHit=-1;
            for(int rx=0; rx<zw; rx++){
                if(barPixel(px[base+rx], tier)){
                    if(runStart<0) runStart=rx;
                    lastHit=rx;
                } else if(runStart>=0 && rx-lastHit>GAP_TOL){
                    addBarSeg(segs,runStart,lastHit,ry,minLen,maxLen,zoneLeft,zoneTop,btnLoc,btnW,btnH);
                    runStart=-1;
                }
            }
            if(runStart>=0) addBarSeg(segs,runStart,lastHit,ry,minLen,maxLen,zoneLeft,zoneTop,btnLoc,btnW,btnH);
        }
        if(segs.isEmpty()) return null;

        // cluster segments belonging to the same bar: similar centre-x, vertically
        // adjacent scanlines. segs are produced in increasing y already.
        int clusterXTol=Math.max(8, w*4/100);
        int rowGap=10; // px of vertical tolerance between a bar's scanlines
        // a health bar is a THIN strip: ~1-1.5% of screen height including border
        int maxBarThick=Math.max(8, h*25/1000);
        // cluster as {sumCx,count,minY,maxY,sumLen}
        java.util.List<int[]> cl=new java.util.ArrayList<>();
        for(int[] s : segs){
            int sy=s[0], scx=s[1], slen=s[2];
            int[] best=null;
            for(int[] c : cl){
                int ccx=c[0]/c[1];
                if(Math.abs(scx-ccx)<=clusterXTol && sy-c[3]<=rowGap){ best=c; break; }
            }
            if(best==null){ cl.add(new int[]{scx,1,sy,sy,slen}); }
            else { best[0]+=scx; best[1]++; if(sy<best[2])best[2]=sy; if(sy>best[3])best[3]=sy; best[4]+=slen; }
        }

        java.util.List<int[]> units=new java.util.ArrayList<>(); // {tapX,tapY}
        // bar bottom -> unit body, plus a user nudge for devices where the dots sit
        // uniformly above/below the units (SETUP -> Smart Scan dot height)
        int bodyDrop=Math.max(10, h*4/100) + h*pool.getSmartNudgeY()/100;
        StringBuilder clrLog=new StringBuilder("smart t"+tier+" bars:");
        for(int[] c : cl){
            int count=c[1], minY=c[2], maxY=c[3];
            if(count<3) continue;                 // needs >=3 scanlines (>=~6px tall)
            if(maxY-minY>maxBarThick) continue;   // tall blob = foliage, not a bar
            int cx=c[0]/count;
            int barW=c[4]/count;
            // VERTICAL ISOLATION: a real bar floats clear of other bar-colored
            // pixels. Foliage that happens to form a thin matching band is part of
            // a larger green region, so the rows just above and below it also
            // match. Reject the cluster if either flanking row is >40% bar-colored
            // across the bar's own width.
            if(flankMatches(px, zw, zh, cx-zoneLeft, minY-zoneTop-6, barW, tier) ||
               flankMatches(px, zw, zh, cx-zoneLeft, maxY-zoneTop+6, barW, tier)) continue;
            int tapY=Math.max(0, Math.min(h-1, maxY+bodyDrop));
            boolean dup=false;
            for(int[] u : units){
                if(Math.abs(u[0]-cx)<=clusterXTol && Math.abs(u[1]-tapY)<=h*5/100){ dup=true; break; }
            }
            if(dup) continue;
            units.add(new int[]{cx,tapY});
            // log the bar's center pixel color so thresholds stay tunable from logs
            int relX=cx-zoneLeft, relY=(minY+maxY)/2-zoneTop;
            if(relX>=0 && relX<zw && relY>=0 && relY<zh){
                int pc=px[relY*zw+relX];
                clrLog.append(" (").append((pc>>16)&0xFF).append(",").append((pc>>8)&0xFF).append(",").append(pc&0xFF).append(")");
            }
        }
        if(units.isEmpty()) return null;
        // scan order: back-to-front (top y first), then left-to-right
        java.util.Collections.sort(units,(a,b2)-> a[1]!=b2[1] ? a[1]-b2[1] : a[0]-b2[0]);
        addScanLog(clrLog.toString());
        return units;
    }

    // True if the zone-relative scanline at relY is more than 40% bar-colored
    // across [relCx-barW/2, relCx+barW/2] — meaning the candidate bar is actually
    // part of a taller colored region. Out-of-zone rows count as clear.
    private boolean flankMatches(int[] px, int zw, int zh, int relCx, int relY, int barW,
                                 int tier){
        if(relY<0 || relY>=zh) return false;
        int x0=Math.max(0, relCx-barW/2), x1=Math.min(zw-1, relCx+barW/2);
        if(x1<=x0) return false;
        int base=relY*zw, hits=0, total=x1-x0+1;
        for(int x=x0;x<=x1;x++) if(barPixel(px[base+x], tier)) hits++;
        return hits*10 > total*4;
    }

    private void addBarSeg(java.util.List<int[]> segs,int xs,int xe,int ry,int minLen,int maxLen,
                           int zoneLeft,int zoneTop,int[] btnLoc,int btnW,int btnH){
        int len=xe-xs+1;
        if(len<minLen || len>maxLen) return;
        int cx=zoneLeft+(xs+xe)/2, cy=zoneTop+ry;
        if(btnW>0 && cx>=btnLoc[0]-30 && cx<=btnLoc[0]+btnW+30
                  && cy>=btnLoc[1]-30 && cy<=btnLoc[1]+btnH+30) return;
        segs.add(new int[]{cy,cx,len});
    }

    // Keep only probes that have real detail (a unit), used for the bench when
    // Smart Scan handled the board. Never returns empty: if every slot scores low
    // it returns the originals so we don't silently skip a full bench.
    private java.util.List<int[]> filterByDetail(Bitmap bmp, java.util.List<int[]> probes){
        try{
            int n=probes.size();
            if(n==0) return probes;
            int w=bmp.getWidth(), h=bmp.getHeight();
            int boxR=Math.max(10, Math.min(w,h)/45);
            float[] m=new float[n];
            for(int i=0;i<n;i++){ int[] p=probes.get(i); m[i]=hexDetail(bmp,p[0],p[1],boxR,w,h); }
            float[] s=m.clone(); java.util.Arrays.sort(s);
            float thresh=s[n/2]*1.12f+1f;
            java.util.List<int[]> out=new java.util.ArrayList<>();
            for(int i=0;i<n;i++) if(m[i]>=thresh) out.add(probes.get(i));
            return out.isEmpty()?probes:out;
        }catch(Exception e){ return probes; }
    }

    // overlap guard: cleared by dispatchTap's own completion path, and forced
    // clear on teardown so a torn-down flow never wedges injection shut
    private void clearInjecting(){ injecting=false; }

    private void dispatchTap(float x, float y, final Runnable onDone){
        dispatchTap(x, y, TAP_STROKE_MS, onDone);
    }
    // UI buttons in the game (menus, shop) often ignore
    // ultra-short synthetic taps that board hexes accept — callers hitting game
    // CHROME pass a longer stroke (UI_TAP_MS) while the fast scan loops keep the
    // quick one.
    private static final int UI_TAP_MS = 80;
    private void dispatchTap(float x, float y, int strokeMs, final Runnable onDone){
        TFTAccessibilityService svc=TFTAccessibilityService.instance;
        if(svc==null){ lastTapOk=false; onDone.run(); return; }
        // never let two injected taps overlap — that is what can drop the user's
        // own touch on some ROMs; the caller still advances via onDone
        if(injecting){ addScanLog("skip overlapping tap"); lastTapOk=false; onDone.run(); return; }
        injecting=true;
        // Injected gestures land on whatever TOUCHABLE window is on top — including
        // our own STOP pill / sigil / HUD. A probe tap that coincided with the STOP
        // pill "pressed" it and killed the scan instantly (a probe at
        // 1184,549 = the pill's old parked spot -> done in 0.3s). Make our windows
        // untouchable for the tap's flight; finish() restores them.
        setOverlaysTouchable(false);
        // onDone MUST run exactly once. Normally the gesture's completion callback
        // fires it, but HyperOS/MIUI frequently DROP that callback — and without a
        // fallback the whole sequence stalls (the hunt buys one champ then freezes;
        // calibration steps never advance). So a timeout fires onDone if the callback
        // never arrives, and a one-shot guard stops it running twice.
        final boolean[] fired={false};
        final Runnable[] fallbackRef=new Runnable[1];
        final Runnable finish=new Runnable(){ public void run(){
            if(fired[0]) return;
            fired[0]=true;
            injecting=false;
            if(!overlayTouchHold) setOverlaysTouchable(true);
            if(fallbackRef[0]!=null) boardHandler.removeCallbacks(fallbackRef[0]);
            onDone.run();
        }};
        // the fallback logs when it has to fire — a dropped completion callback is
        // the fingerprint of the ROM eating the gesture, worth seeing in a report
        fallbackRef[0]=new Runnable(){ public void run(){
            if(!fired[0]){ addScanLog("tap @"+(int)x+","+(int)y+": no gesture callback — assumed landed"); lastTapOk=true; }
            finish.run();
        }};
        boardHandler.postDelayed(fallbackRef[0], strokeMs+500L);
        try{
            android.graphics.Path path=new android.graphics.Path();
            path.moveTo(x,y);
            android.accessibilityservice.GestureDescription.StrokeDescription stroke=
                new android.accessibilityservice.GestureDescription.StrokeDescription(path,0,strokeMs);
            android.accessibilityservice.GestureDescription gesture=
                new android.accessibilityservice.GestureDescription.Builder()
                    .addStroke(stroke).build();
            boolean accepted=svc.dispatchGesture(gesture,
                new android.accessibilityservice.AccessibilityService.GestureResultCallback(){
                    @Override public void onCompleted(android.accessibilityservice.GestureDescription d){ lastTapOk=true; finish.run(); }
                    @Override public void onCancelled(android.accessibilityservice.GestureDescription d){
                        addScanLog("tap CANCELLED by system at "+(int)x+","+(int)y);
                        lastTapOk=false;
                        finish.run();
                    }
                }, null);
            if(!accepted){ addScanLog("tap REJECTED (service not ready) at "+(int)x+","+(int)y); lastTapOk=false; finish.run(); }
        }catch(Exception e){ addScanLog("ERR dispatchTap: "+e.getMessage()); lastTapOk=false; finish.run(); }
    }

    @SuppressWarnings("NewApi")
    private void autoTapNextProbe(){
        if(!autoScanPending) return;
        // skip board probes already identified as a duplicate of an earlier tap
        while(autoTapIndex<autoTapProbes.size() && autoTapSkip.contains(autoTapIndex)) autoTapIndex++;
        if(autoTapIndex>=autoTapProbes.size()){ finishAutoTapScan(); return; }
        // reset miss counter when entering bench phase
        if(autoTapBoardProbeCount>0 && autoTapIndex==autoTapBoardProbeCount){
            autoTapConsecutiveMisses=0;
            addScanLog("auto-tap: bench phase");
        }
        runNote(autoTapIndex+"/"+autoTapProbes.size());
        int[] pt=autoTapProbes.get(autoTapIndex);
        final float px=pt[0], py=pt[1];
        autoTapShotRetry=0;
        autoTapOcrRetry=0;
        addScanLog("auto-tap: probe "+(autoTapIndex+1)+"/"+autoTapProbes.size()+" @"+((int)px)+","+((int)py));
        dispatchTap(px, py, new Runnable(){ public void run(){
            // Wait long enough for the popup to render AND (accessibility path
            // only) for the screenshot rate limit to clear. With FAST SCAN's live
            // capture there is no rate limit — probes run ~2.5x faster.
            long sinceShot=android.os.SystemClock.uptimeMillis()-lastShotMs;
            long wait=scanFastReady ? (POPUP_WAIT_MS+140)
                                    : Math.max(POPUP_WAIT_MS, MIN_SHOT_GAP_MS-sinceShot);
            autoTapHandler.postDelayed(new Runnable(){ public void run(){ captureProbeShot(); }}, wait);
        }});
    }

    @SuppressWarnings("NewApi")
    private void captureProbeShot(){
        if(!autoScanPending) return;
        // FAST SCAN: pull the popup from the live capture stream — no screenshot
        // call, no 1/sec rate limit
        if(scanFastReady){
            Bitmap fast=fastScan.captureScanFrame();
            if(fast!=null){ processProbeShot(fast); return; }
        }
        TFTAccessibilityService svc=TFTAccessibilityService.instance;
        if(svc==null){ finishAutoTapScan(); return; }
        try{
            lastShotMs=android.os.SystemClock.uptimeMillis();
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback(){
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                        try{
                            android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                            Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                            hb.close();
                            Bitmap full=hw.copy(Bitmap.Config.ARGB_8888,false);
                            hw.recycle();
                            processProbeShot(full);
                        }catch(Exception e){
                            addScanLog("ERR auto-tap probe: "+e.getMessage()); advanceAutoTap();
                        }
                    }
                    @Override public void onFailure(int errorCode){
                        // errorCode 3 = ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT: the
                        // rate limiter rejected us. The popup is still on screen, so wait
                        // a full second and retry the SAME probe instead of skipping it.
                        if(errorCode==3 && autoTapShotRetry<3){
                            autoTapShotRetry++;
                            addScanLog("auto-tap shot rate-limited, retry "+autoTapShotRetry);
                            autoTapHandler.postDelayed(new Runnable(){ public void run(){ captureProbeShot(); }}, MIN_SHOT_GAP_MS);
                        } else {
                            addScanLog("ERR auto-tap shot: "+errorCode);
                            advanceAutoTap();
                        }
                    }
                });
        }catch(Exception e){ addScanLog("ERR auto-tap svc: "+e.getMessage()); advanceAutoTap(); }
    }

    // OCR the popup band of one full-frame bitmap and feed the probe pipeline.
    // Shared by the accessibility screenshot and the FAST SCAN live-frame paths.
    private void processProbeShot(final Bitmap full){
        try{
            final int sw=full.getWidth(), sh=full.getHeight();
            // crop to popup band — board rows 39-60%, bench 72%, popups appear above units
            boolean portrait=sh>sw;
            final int cropTop=portrait? sh*8/100 : sh*15/100;
            int cropBot=sh*78/100;
            Bitmap crop=Bitmap.createBitmap(full,0,cropTop,sw,cropBot-cropTop);
            new ScreenScanner(OverlayService.this,null).scanPopupZone(crop,sw,sh,
                new ScreenScanner.ScanCallback(){
                    public void onResult(ScreenScanner.ScanResult r){
                        if(r.detectedBoardUnit!=null&&!r.detectedBoardUnit.isEmpty()
                                &&r.detectedPopupBounds!=null){
                            r.detectedPopupBounds.offset(0,cropTop); // crop->full coords
                            applyAutoTapProbeResult(r,full);
                        } else {
                            full.recycle();
                            applyAutoTapProbeResult(r,null);
                        }
                    }
                    public void onError(String msg){ full.recycle(); addScanLog("auto-tap OCR err: "+msg); advanceAutoTap(); }
                });
        }catch(Exception e){
            // scanPopupZone never registered its callback, so nothing else will
            // recycle this full-screen bitmap — do it here or it leaks (OOM over a long scan)
            full.recycle();
            addScanLog("ERR auto-tap probe: "+e.getMessage()); advanceAutoTap();
        }
    }

    private void advanceAutoTap(){
        autoTapIndex++;
        autoTapNudgeStage=0; // each probe gets up to two position retries
        autoTapHandler.postDelayed(new Runnable(){ public void run(){ autoTapNextProbe(); }},PROBE_GAP_MS);
    }

    // Instant Visual ID: try to recognize each detected unit from the board
    // screenshot using sprites learned in earlier scans. Recognized units are
    // recorded immediately (zero taps, zero screenshots); the rest are returned
    // for the normal tap-and-read loop. Match thresholds live in
    // ChampionTemplates.matchBoardSprite and are strict enough to never guess —
    // an uncertain unit simply gets tapped like before.
    private java.util.List<int[]> visualIdPass(Bitmap bmp, java.util.List<int[]> units){
        java.util.List<int[]> toTap=new java.util.ArrayList<>();
        if(ChampionTemplates.boardTemplateCount()==0) return new java.util.ArrayList<>(units);
        int w=bmp.getWidth(), h=bmp.getHeight();
        int cs=Math.max(48, h*9/100); // crop edge: ~9% of screen height, covers the sprite
        int[] btnLoc=new int[2]; int btnW=0,btnH=0;
        if(button!=null && button.getVisibility()==View.VISIBLE){ button.getLocationOnScreen(btnLoc); btnW=button.getWidth(); btnH=button.getHeight(); }
        for(int[] u : units){
            ChampionTemplates.BoardMatch m=null;
            try{
                int x0=u[0]-cs/2, y0=u[1]-cs/2;
                boolean underButton = btnW>0 && x0<btnLoc[0]+btnW && x0+cs>btnLoc[0]
                                            && y0<btnLoc[1]+btnH && y0+cs>btnLoc[1];
                if(!underButton && x0>=0 && y0>=0 && x0+cs<=w && y0+cs<=h){
                    Bitmap crop=Bitmap.createBitmap(bmp,x0,y0,cs,cs);
                    m=ChampionTemplates.matchBoardSprite(crop);
                    crop.recycle();
                }
            }catch(Exception e){ m=null; } // any failure: this unit just gets tapped normally
            if(m==null){ toTap.add(u); continue; }
            autoScanVisualCount++;
            autoTapHits++;
            addScanLog("visual ID: "+m.name
                    +" sim="+(int)(m.sim*100)+"% margin="+(int)(m.margin*100)+"%");
            pool.add(m.name,1);
            autoScanResults.add(m.name+" ≈"); // ≈ marks a visual match
        }
        if(autoScanVisualCount>0) buzz();
        return toTap;
    }

    private void applyAutoTapProbeResult(ScreenScanner.ScanResult r, final Bitmap sourceBmp){
        if(!autoScanPending){ if(sourceBmp!=null) sourceBmp.recycle(); return; }
        // (boardProbeCount can legitimately be 0 when Visual ID recognized every
        // board unit — then all remaining probes are bench probes)
        boolean inBenchPhase=(autoTapIndex>=autoTapBoardProbeCount);
        if(r.detectedBoardUnit!=null && !r.detectedBoardUnit.isEmpty()){
            final String name=r.detectedBoardUnit;
            final int[] probePos = autoTapIndex<autoTapProbes.size() ? autoTapProbes.get(autoTapIndex) : null;
            buzz();
            autoTapConsecutiveMisses=0;
            autoTapHits++;
            // the popup lists the unit's traits — learn the champ→trait mapping
            // (persists across games; powers the SYNERGIES card on the ODDS tab)
            if(!r.popupTraits.isEmpty()) pool.learnTraits(name, r.popupTraits);
            final boolean onBoard = !inBenchPhase;
            pool.add(name,1);
            autoScanResults.add(name);
            addScanLog("auto-tap: +"+name);
            runNote("+"+SetData.label(name));
            if(sourceBmp!=null){
                final android.graphics.Rect bounds=r.detectedPopupBounds;
                final int spriteSize=Math.max(48, autoTapScreenH*9/100);
                final int gen=autoScanGeneration;
                new Thread(new Runnable(){ public void run(){
                  try{
                    // board-sprite template for Instant Visual ID — only from board
                    // probes (bench sprites are framed differently), and only when
                    // the popup isn't covering the unit
                    if(onBoard && probePos!=null && bounds!=null){
                        android.graphics.Rect spriteRect=new android.graphics.Rect(
                                probePos[0]-spriteSize/2, probePos[1]-spriteSize/2,
                                probePos[0]+spriteSize/2, probePos[1]+spriteSize/2);
                        android.graphics.Rect popupGrown=new android.graphics.Rect(bounds);
                        popupGrown.inset(-20,-20);
                        if(!android.graphics.Rect.intersects(spriteRect, popupGrown)){
                            ChampionTemplates.saveBoardTemplate(OverlayService.this,name,sourceBmp,
                                    probePos[0],probePos[1],spriteSize);
                            // Duplicate-skip: this same screenshot likely shows other
                            // copies of the champion just learned (merged units, or
                            // multiple 1-cost copies). Check the remaining un-tapped
                            // board probes against the sprite just learned so those
                            // copies are recorded now instead of needing their own tap.
                            checkDuplicateProbes(sourceBmp,spriteSize,gen);
                        }
                    }
                  }catch(Exception e){ addScanLog("ERR sprite learning: "+e.getMessage()); }
                  finally{ sourceBmp.recycle(); }   // an uncaught error here would crash the app
                }}).start();
            }
        } else {
            if(sourceBmp!=null) sourceBmp.recycle();
            if(inBenchPhase){
                if(r.detectedPopupBounds!=null){
                    addScanLog("auto-tap: non-champion bench popup, skipping");
                } else {
                    autoTapConsecutiveMisses++;
                    if(autoTapConsecutiveMisses>=3){ finishAutoTapScan(); return; }
                }
            } else {
                // BOARD phase miss. An empty tap on a board probe gets up to two
                // position retries before counting as a real miss: first a nudge
                // down (covers the smart-scan bar->body offset estimate), then a
                // nudge up from the original spot (covers calibrated-grid probes
                // whose error direction is unknown).
                boolean trulyEmpty = r.detectedPopupBounds==null;
                // popup IS open but the name didn't read (mid-animation blur, OCR
                // slip) — re-shoot the same popup once before counting a miss.
                // This is how one of two identical units could go unrecorded.
                if(!trulyEmpty && autoTapOcrRetry<1){
                    autoTapOcrRetry++;
                    addScanLog("auto-tap: popup present but unread — retrying OCR");
                    autoTapHandler.postDelayed(new Runnable(){ public void run(){ captureProbeShot(); }}, 350);
                    return;
                }
                if(!autoTapSwitchedToGrid && trulyEmpty && autoTapNudgeStage<2
                        && autoTapIndex<autoTapBoardProbeCount){
                    int shift=Math.max(8, autoTapScreenH*3/100);
                    int[] pt=autoTapProbes.get(autoTapIndex);
                    if(autoTapNudgeStage==0){
                        pt[1]+=shift;
                        addScanLog("auto-tap: empty, retrying lower");
                    } else {
                        pt[1]-=2*shift;
                        addScanLog("auto-tap: empty, retrying higher");
                    }
                    autoTapNudgeStage++;
                    autoTapHandler.postDelayed(new Runnable(){ public void run(){ autoTapNextProbe(); }},PROBE_GAP_MS);
                    return; // same index, do not count a miss
                }
                autoTapConsecutiveMisses++;
                // If the smart positions produce ONLY empties (no popup hits and no
                // visual IDs), the detection was wrong for this screen — switch to
                // the occupancy-filtered calibrated grid instead of wasting the
                // remaining taps. One switch per scan.
                if(autoTapSmartBoard && !autoTapSwitchedToGrid && autoTapHits==0
                        && autoTapConsecutiveMisses>=3
                        && autoTapFallbackBoard!=null && !autoTapFallbackBoard.isEmpty()){
                    autoTapSwitchedToGrid=true;
                    autoTapProbes=new java.util.ArrayList<>(autoTapFallbackBoard);
                    autoTapProbes.addAll(autoTapBenchProbes);
                    autoTapBoardProbeCount=autoTapFallbackBoard.size();
                    autoTapIndex=-1; // advanceAutoTap() below moves to 0
                    autoTapConsecutiveMisses=0;
                    addScanLog("auto-tap: smart positions all empty, switching to calibrated grid ("
                            +autoTapBoardProbeCount+" probes)");
                    runNote("0/"+autoTapProbes.size());
                } else if(autoTapConsecutiveMisses>=8){
                    autoTapIndex=autoTapBoardProbeCount-1;
                    autoTapConsecutiveMisses=0;
                    addScanLog("auto-tap: 8 board misses, jumping to bench");
                }
            }
        }
        advanceAutoTap();
    }

    // Called from the sprite-learning background thread right after a new board
    // sprite is saved. Crops the same screenshot at every remaining un-tapped
    // board probe and matches it against the (now updated) sprite library — any
    // hit is almost certainly another copy of the champion just confirmed, so it
    // is recorded immediately and that probe is skipped instead of tapped.
    private void checkDuplicateProbes(final Bitmap sourceBmp, final int spriteSize, final int gen){
        final java.util.List<Integer> dupIdx=new java.util.ArrayList<>();
        final java.util.List<ChampionTemplates.BoardMatch> dupMatch=new java.util.ArrayList<>();
        int w=sourceBmp.getWidth(), h=sourceBmp.getHeight();
        // snapshot mutable scan state — this runs on a background thread while the
        // main thread may advance/reassign these between probes
        final java.util.List<int[]> probes=autoTapProbes;
        final int boardCount=Math.min(autoTapBoardProbeCount, probes.size());
        final int fromIdx=autoTapIndex+1;
        for(int i=fromIdx;i<boardCount;i++){
            if(autoTapSkip.contains(i)) continue;
            int[] p=probes.get(i);
            int x0=p[0]-spriteSize/2, y0=p[1]-spriteSize/2;
            if(x0<0||y0<0||x0+spriteSize>w||y0+spriteSize>h) continue;
            Bitmap c=Bitmap.createBitmap(sourceBmp,x0,y0,spriteSize,spriteSize);
            ChampionTemplates.BoardMatch dm=ChampionTemplates.matchBoardSprite(c);
            c.recycle();
            if(dm!=null){ dupIdx.add(i); dupMatch.add(dm); }
        }
        if(dupIdx.isEmpty()) return;
        // boardHandler, not autoTapHandler: finishing the scan clears autoTapHandler,
        // which silently dropped results queued just before the finish
        boardHandler.post(new Runnable(){ public void run(){
            if(gen!=autoScanGeneration) return; // a new scan started; these results are stale
            boolean any=false;
            for(int k=0;k<dupIdx.size();k++){
                int i=dupIdx.get(k);
                if(autoTapSkip.contains(i)) continue; // already handled by another duplicate pass
                ChampionTemplates.BoardMatch dm=dupMatch.get(k);
                autoTapSkip.add(i);
                if(i>=probes.size()) continue; // probe list was reassigned mid-scan
                int[] p=probes.get(i);
                pool.add(dm.name,1);
                autoScanResults.add(dm.name+" ≈");
                autoScanVisualCount++; autoTapHits++;
                addScanLog("dup visual ID: "+dm.name+" (probe "+(i+1)+")");
                any=true;
            }
            if(!any) return;
            buzz();
            // if the scan already finished and its results panel is showing, refresh
            // it now so this late-arriving duplicate is reflected in the pool/results
            if(!autoScanPending && panel!=null && mode==0) showPanel();
        }});
    }

    private void finishAutoTapScan(){
        showList(true);
        autoScanPending=false;
        autoTapHandler.removeCallbacksAndMessages(null);
        hideStopButton();
        teardownStrayOverlays();
        setOverlaysTouchable(true);
        runNote("");
        // one self-scry commits everything: gold, level, XP, stage (champs
        // were committed per probe as they were identified)
        fastScan.applyScanGold(autoScanGold);
        if(autoScanLevel>=0){ level=autoScanLevel; pool.setLevel(autoScanLevel); }
        if(autoScanXpNeed>0) pool.setXp(autoScanXpCur, autoScanXpNeed);
        if(!autoScanStage.isEmpty()) pool.setStageRound(autoScanStage);
        // stale-game heuristic, same as the quick scan path
        if(autoScanLevel>=2 && autoScanLevel<=4 && !pool.isEmpty() && autoTapHits>0) newGameHint=true;
        refreshHud();
        long tookMs=autoScanStartMs>0 ? android.os.SystemClock.uptimeMillis()-autoScanStartMs : 0;
        int found=autoScanResults.size();
        addScanLog("auto-tap: done, "+found+" units ("
                +autoScanVisualCount+" visual) in "+(tookMs/1000)+"."+(tookMs%1000/100)+"s");
        buzzDone();
        mode=0; showPanel();
    }

    @SuppressWarnings("NewApi")
    private void triggerPopupScan(){
        // fast scan enabled: pull a frame from the live capture, no rate limit,
        // no accessibility round-trip. Falls through to the accessibility
        // screenshot if a frame isn't ready yet (capture still warming up).
        if(scanFastReady){
            Bitmap fast=fastScan.captureScanFrame();
            if(fast!=null){
                addScanLog("board scan: fast frame");
                processPopupBitmap(fast);
                return;
            }
        }
        TFTAccessibilityService svc=TFTAccessibilityService.instance;
        if(svc==null){ addScanLog("board scan: svc null"); return; }
        addScanLog("board scan: popup screenshot");
        try{
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback(){
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                        try{
                            android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                            Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                            hb.close();
                            Bitmap bmp=hw.copy(Bitmap.Config.ARGB_8888,false);
                            hw.recycle();
                            processPopupBitmap(bmp);
                        }catch(Exception e){ addScanLog("ERR board scan: "+e.getMessage()); }
                    }
                    @Override public void onFailure(int errorCode){ addScanLog("ERR board scan shot: "+errorCode); }
                });
        }catch(Exception e){ addScanLog("ERR triggerPopupScan: "+e.getMessage()); }
    }

    // shared by the accessibility-screenshot and fast-capture paths: OCR the
    // popup zone and route the result into whichever scan mode is active
    private void processPopupBitmap(Bitmap bmp){
        new ScreenScanner(this,null).scanBitmap(bmp,
            new ScreenScanner.ScanCallback(){
                public void onResult(ScreenScanner.ScanResult r){
                    if(!debugScanPending) return;
                    debugScanPending=false;
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){ public void run(){
                        mode=4; showPanel();
                    }}, 500);
                }
                public void onError(String msg){ addScanLog("board scan OCR err: "+msg); }
            }, ScreenScanner.MODE_POPUP);
    }

    static void deliverScanProjection(android.media.projection.MediaProjection mp){
        OverlayService s=_instance;
        if(s==null){ try{ mp.stop(); }catch(Exception e){} return; }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.fastScan.onScanCaptureGranted(mp));
    }
    static void deliverScanProjectionDenied(){
        OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.fastScan.onScanCaptureDenied());
    }
    // ---- on-screen STOP button + stray-overlay failsafe ----

    // A big, draggable STOP button shown while the hunt or an auto-scan runs. One
    // tap stops whatever is active; it can be dragged out of the way and remembers
    // its spot. Reusing this for every long-running mode means the user never has
    // to chase the small floating sigil to halt the auto-tapping.
    @SuppressWarnings("deprecation")
    // Our own overlay windows (STOP pill, floating sigil, HUD numbers) are part
    // of accessibility screenshots — parked over the board they hide the units
    // underneath from detection. Hidden for the one-shot detection captures and
    // restored in the shot callback. Alpha (not visibility) so no relayout.
    private void setOverlayShotHidden(boolean hidden){
        try{ if(button!=null)      button.setAlpha(hidden?0f:pool.getAlpha()); }catch(Exception e){}
        try{ if(stopBtnView!=null) stopBtnView.setAlpha(hidden?0f:0.97f); }catch(Exception e){}
        try{ if(hudGoldView!=null) hudGoldView.setAlpha(hidden?0f:1f); }catch(Exception e){}
        try{ if(hudXpView!=null)   hudXpView.setAlpha(hidden?0f:1f); }catch(Exception e){}
        // watchdog: if a shot callback is ever dropped (HyperOS), restore anyway —
        // idempotent, and no legitimate hide lasts anywhere near this long
        // one watchdog at a time: stacked timers from earlier hides could pop the
        // overlays back into a later screenshot
        boardHandler.removeCallbacks(shotHiddenWatchdog);
        if(hidden) boardHandler.postDelayed(shotHiddenWatchdog, 8000); // auto-tap scan re-arms between shots
    }

    // What a running scan or hunt has got to, shown on its stop button.
    private String stopLabel="";
    private void runNote(String note){
        if(stopBtnView instanceof TextView) ((TextView)stopBtnView).setText(note.isEmpty()?stopLabel:stopLabel+"  "+note);
    }
    private void showStopButton(final String label){
        hideStopButton();
        stopLabel=label;
        final TextView b=kit().button(label, Kit.MAIN, null);
        b.setPadding(kit().dp(18),0,kit().dp(18),0);
        b.setAlpha(0.97f);
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        final WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-2,-2,wtype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.START;
        // default OFF the board: the old 40%/45% default parked the pill dead on
        // the back row's middle hexes — it appears in accessibility screenshots
        // and hid those units' health bars from the scan entirely. The top strip
        // is outside every scan zone. Still draggable; a moved position is kept.
        int sx=pool.getHudPos(hudKey("stop_x"), dm.widthPixels*63/100);
        int sy=pool.getHudPos(hudKey("stop_y"), dm.heightPixels*1/100);
        // a SAVED position from an old version can still sit on the board — there
        // it swallows injected probe taps (killing the scan instantly) and hides
        // units in detection screenshots. Shove it back to the top strip.
        if(dm.widthPixels>dm.heightPixels){
            float[] a=HexGrid.standardAnchors(dm.widthPixels,dm.heightPixels);
            int bT=Math.round(a[2]-0.16f*dm.heightPixels), bB=Math.round(a[5]+0.06f*dm.heightPixels);
            int bL=Math.round(a[0]-0.15f*dm.heightPixels)-420, bR=Math.round(a[4]+0.15f*dm.heightPixels);
            if(sy>bT-100 && sy<bB && sx>bL && sx<bR){
                addScanLog("stop button was parked over the board — moved to the top strip");
                sx=dm.widthPixels*63/100; sy=dm.heightPixels*1/100;
            }
        }
        lp.x=sx; lp.y=sy;
        stopBtnView=b; stopBtnLp=lp;
        b.setOnTouchListener(new View.OnTouchListener(){
            int ix,iy; float tx,ty; boolean moved;
            public boolean onTouch(View v, MotionEvent e){
                int a=e.getAction();
                if(a==MotionEvent.ACTION_DOWN){ ix=lp.x; iy=lp.y; tx=e.getRawX(); ty=e.getRawY(); moved=false; return true; }
                else if(a==MotionEvent.ACTION_MOVE){
                    int dx=(int)(e.getRawX()-tx), dy=(int)(e.getRawY()-ty);
                    if(Math.abs(dx)>14||Math.abs(dy)>14) moved=true;
                    lp.x=ix+dx; lp.y=iy+dy; try{ wm.updateViewLayout(v,lp); }catch(Exception ex){}
                    return true;
                } else if(a==MotionEvent.ACTION_UP){
                    pool.setHudPos(hudKey("stop_x"),lp.x); pool.setHudPos(hudKey("stop_y"),lp.y);
                    if(!moved) stopActiveMode();
                    return true;
                }
                return false;
            }
        });
        try{ wm.addView(stopBtnView,lp); }catch(Exception ex){ stopBtnView=null; stopBtnLp=null; }
    }
    private void hideStopButton(){
        if(stopBtnView!=null){ try{ wm.removeView(stopBtnView); }catch(Exception e){} stopBtnView=null; }
        stopBtnLp=null;
    }
    // stop whichever long-running mode is active (called by the STOP button)
    private void stopActiveMode(){
        if(huntMode){ stopHuntMode(); return; }
        if(autoScanPending){ finishAutoTapScan(); return; }
        hideStopButton();
    }

    // Failsafe: strip any full-screen, touch-capturing calibration overlay that
    // could otherwise be left attached and swallow every touch. WindowManager views
    // outlive the code that added them, so a missed teardown blocks the whole screen
    // even after the overlay is "off". Called when starting a hunt/scan and on stop.
    private void teardownStrayOverlays(){
        hideCalCaptureView();
        hideGridAdjustView();
        hideProbeDots();
        clearInjecting();
        overlayTouchHold=false;
        setOverlaysTouchable(true);
    }

    // Make the sigil, HUD chips, and stop button touchable or not. Called around
    // injected taps so the gesture reaches TFT instead of landing on our
    // overlay views (which sit on top of the game in the window stack).
    private void setOverlaysTouchable(boolean touchable){
        int f=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if(button!=null && btnLp!=null){
            if(touchable) btnLp.flags&=~f; else btnLp.flags|=f;
            try{ wm.updateViewLayout(button,btnLp); }catch(Exception e){}
        }
        if(hudGoldView!=null && hudGoldLp!=null){
            if(touchable) hudGoldLp.flags&=~f; else hudGoldLp.flags|=f;
            try{ wm.updateViewLayout(hudGoldView,hudGoldLp); }catch(Exception e){}
        }
        if(hudXpView!=null && hudXpLp!=null){
            if(touchable) hudXpLp.flags&=~f; else hudXpLp.flags|=f;
            try{ wm.updateViewLayout(hudXpView,hudXpLp); }catch(Exception e){}
        }
        if(stopBtnView!=null && stopBtnLp!=null){
            if(touchable) stopBtnLp.flags&=~f; else stopBtnLp.flags|=f;
            try{ wm.updateViewLayout(stopBtnView,stopBtnLp); }catch(Exception e){}
        }
    }

    // ---- THE HUNT: shop watcher / auto-buy ----
    // Polls the shop strip once a second (the hard screenshot rate limit) and
    // taps any marked champion's shop card the moment it appears. The player
    // rerolls by hand; the hunt does the buying. Stops on sigil tap or after
    // the 2-minute window.
    private void startHuntMode(){
        if(scanBusy()) return;
        if(Build.VERSION.SDK_INT<31||TFTAccessibilityService.instance==null){
            Toast.makeText(this,accErrorMsg(),Toast.LENGTH_LONG).show();
            return;
        }
        if(pool.getHunt().isEmpty()){
            Toast.makeText(this,Loc.t("Mark a champion first — hold its name in the GRIMOIRE","먼저 챔피언을 표시하세요 — 마법서에서 이름을 길게 누르세요"),Toast.LENGTH_LONG).show();
            return;
        }
        if(!pool.getHuntWarned()){ showHuntWarning(); return; }
        closePanel();
        // Ask for a screen-capture token first: MediaProjection streams frames
        // continuously, so the hunt reacts ~3x faster than the accessibility
        // screenshot path. Denying the dialog falls back to 1/sec automatically.
        try{
            ScanPermActivity.huntRequest=true;
            Intent si=new Intent(this,ScanPermActivity.class);
            si.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(si);
        }catch(Exception e){
            ScanPermActivity.huntRequest=false;
            beginHunt(null);
        }
    }

    // One-time notice: auto-tapping is "taking actions on your behalf", which Riot's
    // third-party policy says it acts on. The player decides, knowing the risk.
    private void showHuntWarning(){
        android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(
                new android.view.ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Dialog_Alert))
            .setTitle(Loc.t("Auto-buy may break Riot's rules", "자동 구매는 라이엇 규정에 위배될 수 있습니다"))
            .setMessage(Loc.t("THE HUNT taps the shop for you. Riot's third-party policy lists "
                    +"\"taking actions on your behalf (botting or scripting)\" and automation programs "
                    +"as things it can act on, including account suspension. Riot has not approved "
                    +"this app. Use it at your own risk, or only mark champions and tap them yourself.",
                    "사냥은 상점을 대신 탭합니다. 라이엇 제3자 정책은 ‘대신 행동하기(봇·스크립트)’와 자동화 프로그램을 "
                    +"제재 대상(계정 정지 포함)으로 명시합니다. 라이엇은 이 앱을 승인하지 않았습니다. "
                    +"본인 책임으로 사용하거나, 챔피언만 표시하고 직접 탭하세요."))
            .setPositiveButton(Loc.t("I understand, start", "이해했습니다, 시작"), new android.content.DialogInterface.OnClickListener(){
                public void onClick(android.content.DialogInterface d, int w){ pool.setHuntWarned(true); startHuntMode(); }})
            .setNegativeButton(Loc.t("Cancel", "취소"), null)
            .create();
        dlg.getWindow().setType(wtype());   // a service has no activity window to attach to
        dlg.show();
    }

    static void deliverHuntProjection(android.media.projection.MediaProjection mp){
        OverlayService s=_instance;
        if(s==null){ try{ mp.stop(); }catch(Exception e){} return; }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.beginHunt(mp));
    }
    static void deliverHuntDenied(){
        OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(()->s.beginHunt(null));
    }

    private void beginHunt(android.media.projection.MediaProjection mp){
        closePanel(); // may have been reopened while the capture dialog was up
        teardownStrayOverlays();
        huntMode=true;
        showList(false);   // its champion names must never be read as shop cards
        huntBusy=false; huntOcrBusy=false;
        huntBuys.clear();
        huntCooldown.clear();
        huntPendingBuys.clear();
        huntLastShopMs=System.currentTimeMillis();
        android.util.DisplayMetrics hdm=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(hdm);
        huntBandTop=goldWatch.shopAtTop(hdm.heightPixels>hdm.widthPixels);
        huntBandLocked=false; huntBandMisses=0;
        huntProjection=mp;
        if(mp!=null) setupHuntCapture(); else huntFast=false;
        if(!huntFast && mp!=null){ // capture setup failed — drop the projection
            releaseHuntCapture();
        }
        addScanLog("hunt: started (runs until stopped), marks="+pool.getHunt()
                +(huntFast?" (fast capture, OCR-paced)":" (1/sec fallback)"));
        Toast.makeText(this,Loc.t("⛧ The hunt begins"+(huntFast?" — swift eyes":"")
                +" — reroll freely, marked champs are bought for you. Tap STOP to end.",
                "⛧ 사냥 시작"+(huntFast?" — 빠른 감지":"")
                +" — 마음껏 리롤하세요, 표시한 챔피언은 자동 구매됩니다. 끝내려면 STOP 탭."),Toast.LENGTH_LONG).show();

        
        showStopButton(Loc.t("Stop auto-buy", "자동 구매 멈추기"));

        if(huntFast){
            huntPollRunnable=new Runnable(){ public void run(){
                if(!huntMode) return;
                huntFastPoll();
                // 100ms tick: OCR latency is the real pace (huntOcrBusy gates), so
                // this just trims dead time between one read finishing and the next
                boardHandler.postDelayed(this, 100);
            }};
            // give TFT a moment to settle back in front after the capture dialog
            boardHandler.postDelayed(huntPollRunnable, 400);
        } else {
            huntPollRunnable=new Runnable(){ public void run(){
                if(!huntMode) return;
                if(!huntBusy) huntShopScan();
                boardHandler.postDelayed(this, MIN_SHOT_GAP_MS+80);
            }};
            boardHandler.postDelayed(huntPollRunnable, 600);
        }
    }

    private void setupHuntCapture(){
        try{
            android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            int w=dm.widthPixels, h=dm.heightPixels;
            // Android 14 requires a registered callback before createVirtualDisplay()
            huntProjection.registerCallback(new android.media.projection.MediaProjection.Callback(){}, boardHandler);
            huntReader=android.media.ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
            huntVd=huntProjection.createVirtualDisplay("scryer-hunt",w,h,dm.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                huntReader.getSurface(),null,null);
            huntFast=true;
            addScanLog("hunt: fast capture ready "+w+"x"+h);
        }catch(Exception e){
            addScanLog("ERR hunt capture setup: "+e.getMessage()+" — using 1/sec fallback");
            huntFast=false;
        }
    }

    private void releaseHuntCapture(){
        huntFast=false;
        try{ if(huntVd!=null) huntVd.release(); }catch(Exception e){}
        huntVd=null;
        try{ if(huntReader!=null) huntReader.close(); }catch(Exception e){}
        huntReader=null;
        try{ if(huntProjection!=null) huntProjection.stop(); }catch(Exception e){}
        huntProjection=null;
        ScanService.stop(this);
    }

    // Fast path: pull the latest streamed frame (no screenshot call, no rate
    // limit), crop the shop strip, OCR it. Skips the frame if a buy-tap or an
    // OCR pass is still in flight — OCR latency is the only pacing left.
    private void huntFastPoll(){
        if(!huntMode||huntBusy||huntOcrBusy||huntReader==null) return;
        // the system can kill the accessibility service mid-hunt (HyperOS/MIUI);
        // without it every tap is a no-op, so stop instead of buzzing forever
        if(TFTAccessibilityService.instance==null){ stopHuntMode(); return; }
        // our own open panel covers the shop band and its champion-name chips get
        // read as shop cards ("Jinx" in the pool grid -> phantom buy) — wait
        if(panel!=null) return;
        android.media.Image img=null;
        try{
            img=huntReader.acquireLatestImage();
            if(img==null) return;
            android.media.Image.Plane plane=img.getPlanes()[0];
            int w=img.getWidth(), h=img.getHeight();
            int pixStride=plane.getPixelStride();
            int rowPadding=plane.getRowStride()-pixStride*w;
            Bitmap full=Bitmap.createBitmap(w+rowPadding/pixStride,h,Bitmap.Config.ARGB_8888);
            full.copyPixelsFromBuffer(plane.getBuffer());
            img.close(); img=null;
            // Band chosen by the auto-lock (see huntBandTop): scanning only the
            // shop's band (not the whole frame) also avoids matching bench unit
            // labels, which would mis-tap the bench instead of a shop card.
            boolean shopTop=huntBandTop;
            final int cropTop=shopTop? h*5/100 : h*60/100;
            int cropBot   =   shopTop? h*47/100 : h*95/100;
            Bitmap crop=Bitmap.createBitmap(full,0,cropTop,w,cropBot-cropTop);
            full.recycle();
            huntOcrBusy=true;
            final long frameMs=System.currentTimeMillis();
            new ScreenScanner(this,null).scanShopStrip(crop,w,h,
                new ScreenScanner.ScanCallback(){
                    public void onResult(ScreenScanner.ScanResult r){ huntOcrBusy=false; handleHuntResult(r,cropTop,frameMs); }
                    public void onError(String msg){ huntOcrBusy=false; }
                });
        }catch(Exception e){
            if(img!=null){ try{ img.close(); }catch(Exception e2){} }
            // a throw between huntOcrBusy=true and the OCR call would wedge the
            // gate shut and silently kill the hunt — always reopen it here
            huntOcrBusy=false;
            addScanLog("hunt frame err: "+e.getMessage());
        }
    }

    /** Called when another app takes the screen: the hunt reads the whole display,
     *  so it must never keep tapping outside TFT. */
    static void stopHuntIfRunning(){
        final OverlayService s=_instance;
        if(s==null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){ public void run(){
            if(s.huntMode){
                Toast.makeText(s,Loc.t("Hunt stopped — TFT left the screen","사냥 중지됨 — TFT가 화면에서 벗어났습니다"),Toast.LENGTH_LONG).show();
                s.stopHuntMode(false);
            }
        }});
    }

    private void stopHuntMode(){ stopHuntMode(true); }

    private void stopHuntMode(boolean reopenPanel){
        huntMode=false;
        showList(true);
        if(huntPollRunnable!=null){ boardHandler.removeCallbacks(huntPollRunnable); huntPollRunnable=null; }
        releaseHuntCapture();
        hideStopButton();
        teardownStrayOverlays();
        runNote("");
        buzzDone();
        addScanLog("hunt: stopped, bought "+huntBuys.size()+" "+huntBuys);
        refreshHud();
        if(reopenPanel){ mode=0; showPanel(); }
    }

    @SuppressWarnings("NewApi")
    private void huntShopScan(){
        TFTAccessibilityService svc=TFTAccessibilityService.instance;
        if(svc==null){ stopHuntMode(); return; }
        if(panel!=null) return; // panel covers the shop band — its chips read as shop cards
        long sinceShot=android.os.SystemClock.uptimeMillis()-lastShotMs;
        if(sinceShot<MIN_SHOT_GAP_MS) return; // poll loop will come back around
        try{
            lastShotMs=android.os.SystemClock.uptimeMillis();
            svc.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback(){
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult result){
                        if(!huntMode) return;
                        try{
                            android.hardware.HardwareBuffer hb=result.getHardwareBuffer();
                            Bitmap hw=Bitmap.wrapHardwareBuffer(hb,null);
                            hb.close();
                            Bitmap full=hw.copy(Bitmap.Config.ARGB_8888,false);
                            hw.recycle();
                            int sw=full.getWidth(), sh=full.getHeight();
                            // band chosen by the auto-lock (see huntBandTop)
                            boolean shopTop=huntBandTop;
                            final int cropTop=shopTop? sh*5/100 : sh*60/100;
                            int cropBot   =   shopTop? sh*47/100 : sh*95/100;
                            Bitmap crop=Bitmap.createBitmap(full,0,cropTop,sw,cropBot-cropTop);
                            full.recycle();
                            final long frameMs=System.currentTimeMillis();
                            new ScreenScanner(OverlayService.this,null).scanShopStrip(crop,sw,sh,
                                new ScreenScanner.ScanCallback(){
                                    public void onResult(ScreenScanner.ScanResult r){ handleHuntResult(r,cropTop,frameMs); }
                                    public void onError(String msg){ addScanLog("hunt OCR err: "+msg); }
                                });
                        }catch(Exception e){ addScanLog("ERR hunt scan: "+e.getMessage()); }
                    }
                    @Override public void onFailure(int errorCode){ /* rate-limited shot — next poll retries */ }
                });
        }catch(Exception e){ addScanLog("ERR huntShopScan: "+e.getMessage()); }
    }

    private void handleHuntResult(ScreenScanner.ScanResult r, final int cropTop, final long frameMs){
        if(!huntMode) return;
        // shop-band auto-lock: a band that shows card names is the shop; a band
        // that stays empty is the wrong guess (or the shop is closed) — flip and
        // try the other one until cards appear, then lock. If a locked band goes
        // quiet for a long stretch (rotation, layout change), search again.
        long now=System.currentTimeMillis();
        if(r.shopChampions.isEmpty()){
            huntBandMisses++;
            if(!huntBandLocked && huntBandMisses>=3){
                huntBandTop=!huntBandTop; huntBandMisses=0;
                addScanLog("hunt: no shop text — trying the "+(huntBandTop?"top":"bottom")+" band");
            } else if(huntBandLocked && huntBandMisses>=12){
                huntBandLocked=false; huntBandMisses=0;
                addScanLog("hunt: shop lost — searching both bands again");
            }
            if(now-huntLastShopMs>HUNT_IDLE_MS){
                Toast.makeText(this,Loc.t("Hunt stopped — no shop seen for a minute","사냥 중지됨 — 1분째 상점이 보이지 않습니다"),Toast.LENGTH_LONG).show();
                stopHuntMode();
                return;
            }
        } else {
            if(!huntBandLocked) addScanLog("hunt: shop found in the "+(huntBandTop?"top":"bottom")+" band");
            huntBandLocked=true; huntBandMisses=0; huntLastShopMs=now;
        }
        // Resolve taps from earlier frames. An empty read proves nothing (OCR miss,
        // panel in the way), so wait for a read that shows cards. A tap is judged
        // only by a frame captured AFTER the shop had time to redraw, and only
        // against the shop as it was when we tapped (HuntLogic.bought): a re-roll
        // in between is not a buy.
        if(!huntPendingBuys.isEmpty() && !r.shopChampions.isEmpty()){
            java.util.Iterator<java.util.Map.Entry<String,HuntPending>> it=huntPendingBuys.entrySet().iterator();
            while(it.hasNext()){
                java.util.Map.Entry<String,HuntPending> e=it.next();
                HuntPending hp=e.getValue();
                if(frameMs-hp.tapMs<HUNT_CONFIRM_MS){
                    if(now-hp.tapMs>HUNT_PENDING_MAX_MS) it.remove();
                    continue; // frame is from before the shop could redraw
                }
                String pn=e.getKey();
                int n=HuntLogic.bought(hp.shopBefore, r.shopChampions, pn, hp.taps);
                if(n>0){
                    pool.add(pn,n); // bought copies leave the pool
                    for(int i=0;i<n;i++) huntBuys.add(pn);
                    addScanLog("hunt: confirmed buy "+pn+(n>1?" x"+n:""));
                    refreshHud();
                } else if(n<0){
                    addScanLog("hunt: shop changed after tapping "+pn+" — not counted");
                } else {
                    addScanLog("hunt: "+pn+" still in shop — not bought (unaffordable)");
                }
                it.remove();
            }
        }
        // a frame this old may show a shop that has since been re-rolled — a tap
        // from it could land on a different card, so only use fresh frames to buy
        if(now-frameMs>HUNT_MAX_FRAME_MS) return;
        // The shop band does NOT contain the player's gold counter (it sits bottom-
        // right in landscape, below the shop). The 1-2 digit numbers in this band are
        // the cards' COST badges, which must not be mistaken for gold — so don't sync
        // the HUD from here and buy on faith. TFT simply ignores a tap you can't
        // afford, and the marked champ is retried on the next poll once gold is up.
        final java.util.List<String> toBuy=new java.util.ArrayList<>();
        final java.util.List<int[]> tapAt=new java.util.ArrayList<>();
        for(int i=0;i<r.shopChampions.size();i++){
            String name=r.shopChampions.get(i);
            if(!pool.isHunted(name)) continue;
            Long cd=huntCooldown.get(name);
            if(cd!=null && now<cd) continue; // just bought — card may be stale in this frame
            toBuy.add(name);
            tapAt.add(r.shopChampPos.get(i));
        }
        if(toBuy.isEmpty()) return;
        huntBusy=true;
        huntBuyNext(toBuy, tapAt, 0, cropTop, new java.util.ArrayList<>(r.shopChampions));
    }

    private void huntBuyNext(final java.util.List<String> names, final java.util.List<int[]> pos,
                             final int idx, final int cropTop, final java.util.List<String> shopBefore){
        if(!huntMode || idx>=names.size()){ huntBusy=false; return; }
        final String name=names.get(idx);
        int[] pt=pos.get(idx);
        addScanLog("hunt: buying "+name+" @"+pt[0]+","+(cropTop+pt[1]));
        dispatchTap(pt[0], cropTop+pt[1], new Runnable(){ public void run(){
            if(!lastTapOk){
                // service gone, tap skipped or rejected: nothing was sent, so no cooldown,
                // no pending buy, no buzz — the next frame simply tries again
                addScanLog("hunt: tap on "+name+" not sent");
            } else {
                // fast capture sees the next shop within ~0.4s, so a short cooldown is
                // enough to outlive the stale frame; the 1/sec path needs more margin.
                // A premature re-tap is harmless anyway — the slot is empty once bought
                // and TFT ignores taps on empty slots.
                long t=System.currentTimeMillis();
                huntCooldown.put(name, t+(huntFast?550:2500));
                // don't count yet — a later frame must show the card gone (handleHuntResult),
                // so taps that did nothing (unaffordable) are never counted
                HuntPending hp=huntPendingBuys.get(name);
                if(hp==null){ hp=new HuntPending(t,shopBefore); huntPendingBuys.put(name,hp); }
                hp.taps++; hp.tapMs=t;
                buzz();
                {
                    runNote("+"+SetData.label(name));
                    boardHandler.postDelayed(new Runnable(){ public void run(){
                        if(huntMode) runNote("");
                    }},1200);
                }
            }
            boardHandler.postDelayed(new Runnable(){ public void run(){
                huntBuyNext(names,pos,idx+1,cropTop,shopBefore);
            }},70);
        }});
    }

    // opens the GitHub releases page in the user's browser. Uses an Intent,
    // which does NOT require the INTERNET permission -- the browser handles
    // the network, so the app stays fully offline.
    void openLatest(){
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            closePanel();
        } catch(Exception e){ android.util.Log.w("TFTScryer","openLatest failed: "+e.getMessage()); }
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig){
        super.onConfigurationChanged(newConfig);
        // if tap-calibration or grid-adjust was active, cancel it — the overlay will be wrong size
        if(calCaptureView!=null){ calStep=0; hideCalCaptureView(); }
        if(gridAdjustView!=null) hideGridAdjustView();
        // screen rotated: every window goes back to its place for this orientation
        side.closePop();
        boolean reopen=panel!=null; int tab=mode;
        closePanel();
        rebuildList();
        if(reopen){ mode=tab; showPanel(); }
        if(hudGoldView != null){
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            // reload each chip's SAVED position for this orientation instead of
            // clamping the other orientation's live values — the clamp squashed
            // the landscape spot on every portrait trip and never restored it,
            // dragging the pinned gold-read band with it (gold misreads after
            // rotating or exiting the game)
            hudGoldLp.x=pool.getHudPos(hudKey("hud_gx"), dm.widthPixels*84/100);
            hudGoldLp.y=pool.getHudPos(hudKey("hud_gy"), dm.heightPixels*80/100);
            hudXpLp.x=pool.getHudPos(hudKey("hud_xx"), dm.widthPixels*2/100);
            hudXpLp.y=pool.getHudPos(hudKey("hud_xy"), dm.heightPixels*14/100);
            try{ wm.updateViewLayout(hudGoldView, hudGoldLp); }catch(Exception e){}
            try{ wm.updateViewLayout(hudXpView, hudXpLp); }catch(Exception e){}
        }
    }

    @Override public void onDestroy(){
        super.onDestroy();
        _instance=null;
        if(huntPollRunnable!=null){ boardHandler.removeCallbacks(huntPollRunnable); huntPollRunnable=null; }
        // also drop the untracked anonymous boardHandler callbacks (flash restorers,
        // hunt-buy chains, etc.) so none fire after shutdown holding a stale reference
        boardHandler.removeCallbacksAndMessages(null);
        releaseHuntCapture();
        fastScan.releaseScanCapture();
        autoTapHandler.removeCallbacksAndMessages(null);
        listBack.removeCallbacksAndMessages(null);
        side.closePop();
        panelDismissHandler.removeCallbacksAndMessages(null); panelDismissRunnable=null;
        hideCalCaptureView();
        hideGridAdjustView();
        hideProbeDots();
        hideImageScan();
        hideStopButton();
        clearInjecting();
        goldWatch.stopGoldWatch();
        try{ if(button!=null) wm.removeView(button); }catch(Exception e){}
        try{ if(closeView!=null) wm.removeView(closeView); }catch(Exception e){}
        removeHud();
        closePanel();
    }
    @Override public IBinder onBind(Intent i){ return null; }
}
