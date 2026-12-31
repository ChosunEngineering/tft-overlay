package com.xanfiend.tftoverlay;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The screen outside the game: start the overlay, switch on what it needs, pick the
 * deck, and look things up. Pages replace each other inside this one activity.
 */
public class MainActivity extends Activity {

    static final int HOME=0, DECK=1, ITEMS=2, TRAITS=3, HELP=4, HOWTO=5, CHANGES=6, LEGAL=7;

    private Kit k;
    private Deck deck;
    private DeckPage deckPage;
    private Reference reference;
    private int page=HOME, helpPart=0;
    private ScrollView scroll;
    private boolean clearArmed=false;
    private String updateState="";
    private static boolean autoCheckedUpdate = false; // once per process, not once per screen rotation

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        // overlay any synced set data before the UI reads SetData (set name, etc.)
        RemoteData.loadCachedOrBundled(this);
        k=new Kit(this, 1f);
        deck=new Deck(this);
        Reference.Host host=new Reference.Host(){
            public void rebuild(){ show(page, true); }
            public boolean wide(){ return getResources().getConfiguration().screenWidthDp>=600; }
        };
        reference=new Reference(host);
        deckPage=new DeckPage(host, deck, true);
        getWindow().getDecorView().setBackgroundColor(Kit.INK);
        getWindow().setStatusBarColor(Kit.INK); getWindow().setNavigationBarColor(Kit.INK);
        if(b!=null){ page=b.getInt("page",HOME); helpPart=b.getInt("help",0); }

        // one-time privacy + permissions disclosure on very first launch
        if(!new Pool(this).getPrivacySeen()) showFirstNotice();

        // refresh the cached set data in the background for next launch (silent)
        RemoteData.syncAsync(this, null);

        // quiet check on launch: only speaks up when a newer release exists
        if(!autoCheckedUpdate){
            autoCheckedUpdate = true;
            Updater.checkAsync(this, new Updater.CheckCallback(){
                public void onResult(boolean available, String latest){
                    if(available) Updater.promptAndInstall(MainActivity.this, latest);
                }
                public void onError(String msg){ /* stay silent on launch */ }
            });
        }
    }
    @Override protected void onSaveInstanceState(Bundle b){ super.onSaveInstanceState(b); b.putInt("page",page); b.putInt("help",helpPart); }
    // permissions are switched on in the system settings, so look again on every return
    @Override protected void onResume(){ super.onResume(); show(page, true); }

    @Override public void onBackPressed(){
        if(page==DECK && deckPage.back()) return;
        if(page==CHANGES){ show(HOWTO,false); return; }
        if(page!=HOME){ show(HOME,false); return; }
        super.onBackPressed();
    }

    private void go(int p){ if(p==DECK) deckPage.home(); show(p,false); }

    void show(int p, boolean keepScroll){
        final int y = keepScroll && scroll!=null ? scroll.getScrollY() : 0;
        page=p; if(p!=HOME) clearArmed=false;
        LinearLayout body=k.col();
        body.setPadding(k.dp(20),k.dp(p==HOME?28:8),k.dp(20),k.dp(28));
        switch(p){
            case DECK:   head(body, Loc.t("My deck","내 덱")); deckPage.build(body,k); break;
            case ITEMS:  head(body, Loc.t("Item recipes","아이템 조합표")); reference.items(body,k); break;
            case TRAITS: head(body, Loc.t("Traits","특성")); reference.traits(body,k); break;
            case HELP:   head(body, Loc.t("Early game and positioning","초반 운영과 배치")); help(body); break;
            case HOWTO:  head(body, Loc.t("How to use, updates","사용 방법과 업데이트")); howTo(body); break;
            case CHANGES:head(body, Loc.t("Earlier versions","이전 버전 기록")); changes(body); break;
            case LEGAL:  head(body, Loc.t("Privacy and license","개인정보와 라이선스")); legal(body); break;
            default:     home(body);
        }
        scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(Kit.INK);
        // lines longer than this get hard to follow on a tablet
        FrameLayout f=new FrameLayout(this);
        int max=k.sz(640), w=getResources().getDisplayMetrics().widthPixels;
        f.addView(body, new FrameLayout.LayoutParams(Math.min(max,w), -1, Gravity.CENTER_HORIZONTAL));
        scroll.addView(f, new FrameLayout.LayoutParams(-1,-1));
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener(){
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in){
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in;
            }
        });
        setContentView(scroll);
        scroll.requestApplyInsets();
        if(y>0) scroll.post(new Runnable(){ public void run(){ scroll.scrollTo(0,y); }});
    }

    private void head(LinearLayout root, String title){
        LinearLayout h=k.row();
        h.addView(k.iconButton(Kit.Icon.BACK, Loc.t("Back","뒤로"), new View.OnClickListener(){ public void onClick(View v){ onBackPressed(); }}));
        h.addView(k.line(title, 19, Kit.TEXT, true), k.grow(2));
        LinearLayout.LayoutParams lp=k.wide(8); lp.leftMargin=-k.dp(12); lp.bottomMargin=k.dp(14);
        root.addView(h, lp);
    }

    // ---- first page ----
    private void home(LinearLayout root){
        root.addView(k.text("TFT Scryer", 27, Kit.TEXT, true), k.wide(8));
        int champs=0; for(String[] c : SetData.CHAMPS) champs+=c.length;
        String set=SetData.SET_NAME.split(" - ")[0];
        boolean test=BuildConfig.VERSION_NAME.endsWith("-test");
        root.addView(k.text((test?Loc.t("Test build "+BuildConfig.VERSION_NAME.replace("-test","")+", ","시험판 "+BuildConfig.VERSION_NAME.replace("-test","")+", "):"")
              + Loc.t(set+", patch "+SetData.PATCH+", "+champs+" champions",
                set.replace("Set ","세트 ")+", 패치 "+SetData.PATCH+", 챔피언 "+champs+"명"), 13.5f, Kit.SUB, false), k.wide(8));

        TextView start=k.button(Loc.t("Start the overlay","오버레이 시작"), Kit.MAIN, new View.OnClickListener(){ public void onClick(View v){ startOverlay(-1); }});
        start.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, k.sz(18)); start.setMinHeight(k.sz(60));
        root.addView(start, k.wide(26));
        TextView hint=k.body(deck.size()==0 ? Loc.t("Pick your deck first and it stays beside the board.","덱을 먼저 골라 두면 게임 옆에 떠 있어요.")
                                           : Loc.t("Your deck appears beside the board.","누르면 고른 덱이 게임 옆에 떠요."));
        hint.setGravity(Gravity.CENTER); root.addView(hint, k.wide(10));

        // permissions: only what is missing asks for anything
        boolean draw=canDraw();
        LinearLayout card=k.col(); card.setBackground(k.fill(Kit.RAISED,14)); card.setPadding(k.dp(16),k.dp(6),k.dp(16),k.dp(6));
        card.addView(permission(draw, Loc.t("Show over other apps","다른 앱 위에 표시"), Loc.t("Needed to show the list","목록을 띄우는 데 필요해요"),
            new View.OnClickListener(){ public void onClick(View v){
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName()))); }}));
        root.addView(card, k.wide(24));

        int n=deck.size();
        LinearLayout menu=k.col(); root.addView(menu, k.wide(18));
        item(menu, Loc.t("My deck","내 덱"), n==0?Loc.t("empty","비어 있음"):Loc.t(n+" champions","챔피언 "+n+"명"), DECK);
        item(menu, Loc.t("Item recipes","아이템 조합표"), null, ITEMS);
        item(menu, Loc.t("Traits","특성"), null, TRAITS);
        item(menu, Loc.t("Early game and positioning","초반 운영과 배치"), null, HELP);
        menu.addView(k.menuRow(Loc.t("List size and settings","목록 크기와 설정"), null, null, true, new View.OnClickListener(){ public void onClick(View v){ startOverlay(OverlayService.TAB_SETTINGS); }}));
        menu.addView(k.rule());
        final Pool pool=new Pool(this);
        if(!pool.isEmpty()){
            menu.addView(k.menuRow(clearArmed?Loc.t("Tap again to clear","한 번 더 누르면 지워요"):Loc.t("Clear the last game's records","지난 게임 기록 지우기"), null,
                Loc.t(pool.seenSorted().size()+" recorded", pool.seenSorted().size()+"명 기록됨"), true, new View.OnClickListener(){ public void onClick(View v){
                    if(clearArmed){ pool.reset(); clearArmed=false; stopService(new Intent(MainActivity.this, OverlayService.class)); toast(Loc.t("Cleared","지웠어요")); }
                    else clearArmed=true;
                    show(HOME,true);
                }}));
            menu.addView(k.rule());
        }
        item(menu, Loc.t("How to use, updates","사용 방법과 업데이트"), null, HOWTO);

        root.addView(new View(this), new LinearLayout.LayoutParams(1,0,1f));
        TextView credit=k.text(Loc.t("Based on RvxDevLV/tft-overlay by @xanfiend\nMIT license and privacy","원본 앱 RvxDevLV/tft-overlay, @xanfiend\nMIT 라이선스와 개인정보 안내"), 12.5f, Kit.SUB, false);
        credit.setLineSpacing(0,1.35f); credit.setMinHeight(k.sz(48)); credit.setGravity(Gravity.CENTER_VERTICAL);
        credit.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ go(LEGAL); }});
        root.addView(credit, k.wide(20));
    }
    private void item(LinearLayout menu, String title, String state, final int p){
        menu.addView(k.menuRow(title, null, state, true, new View.OnClickListener(){ public void onClick(View v){ go(p); }}));
        menu.addView(k.rule());
    }
    private View permission(boolean on, String title, String why, View.OnClickListener fix){
        LinearLayout r=k.row(); r.setMinimumHeight(k.sz(64));
        r.addView(new Kit.Icon(this, on?Kit.Icon.CHECK:Kit.Icon.ALERT, on?Kit.GOOD:Kit.WARN), k.box(k.sz(22), k.sz(22), 0));
        LinearLayout t=k.col(); t.addView(k.text(title, 15, Kit.TEXT, true)); t.addView(k.body(why), k.wide(4)); t.setPadding(0,k.dp(8),0,k.dp(8));
        r.addView(t, k.grow(14));
        if(on) r.addView(k.line(Loc.t("On","켜짐"), 13.5f, Kit.GOOD, true), k.wrap(10));
        else r.addView(k.button(Loc.t("Turn on","켜기"), Kit.MAIN, fix), k.wrap(10));
        return r;
    }

    private void startOverlay(int tab){
        if(!canDraw()){ toast(Loc.t("Turn on Show over other apps first","먼저 다른 앱 위에 표시를 켜 주세요")); return; }
        Intent svc=new Intent(this, OverlayService.class).putExtra(OverlayService.EXTRA_TAB, tab);
        if(Build.VERSION.SDK_INT>=26) startForegroundService(svc); else startService(svc);
        if(tab<0){ toast(Loc.t("The list is on. Open TFT.","목록을 띄웠어요. TFT로 가세요.")); moveTaskToBack(true); }
    }

    // ---- other pages ----
    private void help(LinearLayout root){
        root.addView(k.choices(Loc.ko()?new String[]{"초반 운영","배치"}:new String[]{"Early game","Positioning"}, new int[]{0,1}, helpPart,
            new Kit.Pick(){ public void pick(int v){ helpPart=v; show(HELP,true); }}), k.wide(0));
        LinearLayout p=k.col(); root.addView(p, k.wide(14));
        if(helpPart==0) reference.opening(p,k,0); else reference.positions(p,k);
    }
    private void howTo(LinearLayout root){
        String[][] tips=Loc.ko()?new String[][]{
            {"게임 전에 덱 고르기","챔피언을 고르고 맡은 역할, 목표 별, 아이템을 넣어 두세요. 메모도 적을 수 있어요."},
            {"챔피언 누르기","목록에서 이름을 누르면 아이템과 조합 재료가 나와요."},
            {"목록 옮기기","목록 맨 윗줄을 누른 채 끌면 돼요. 화면 아래 칸에 놓으면 꺼져요."},
            {"글씨가 작으면","목록 크기와 설정에서 크게로 바꾸세요."},
        }:new String[][]{
            {"Pick a deck before the game","Choose champions, their part, the star to aim for and their items. You can add a note."},
            {"Tap a champion","The list opens a card with the items and what they are made of."},
            {"Move the list","Hold the strip at its top and drag. Drop it on the box at the bottom to switch it off."},
            {"Text too small?","Pick a larger size under List size and settings."},
        };
        for(String[] t : tips){ root.addView(k.heading(t[0]), k.wide(12)); root.addView(k.body(t[1]), k.wide(5)); }
        root.addView(k.rule(), ruleTop(20));
        root.addView(k.menuRow(Loc.t("Check for an update","업데이트 확인"), null, updateState.isEmpty()?OverlayService.APP_VERSION:updateState, true, new View.OnClickListener(){ public void onClick(View v){ checkUpdate(); }}));
        root.addView(k.rule());
        root.addView(k.menuRow(Loc.t("Earlier versions","이전 버전 기록"), null, null, true, new View.OnClickListener(){ public void onClick(View v){ go(CHANGES); }}));
        // Only shown when something looks off, so a normal device stays uncluttered.
        if(!DeviceIntegrity.looksClean()){
            root.addView(k.rule());
            root.addView(k.body(Loc.t("This looks like a rooted phone or an emulator. Everything works the same, but install this app only from its own GitHub releases page.",
                "루팅된 폰이나 에뮬레이터로 보여요. 기능은 똑같지만, 앱은 이 프로젝트의 GitHub 릴리스에서만 설치해 주세요.")), k.wide(14));
        }
    }
    private LinearLayout.LayoutParams ruleTop(int top){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1, Math.max(1,k.dp(1))); p.topMargin=k.dp(top); return p; }

    private void checkUpdate(){
        setUpdate(Loc.t("Checking","확인 중"));
        Updater.checkAsync(this, new Updater.CheckCallback(){
            public void onResult(boolean available, String latest){
                setUpdate(available ? Loc.t("v"+latest+" is out","v"+latest+" 나옴") : Loc.t("Up to date","최신이에요"));
                if(available) Updater.promptAndInstall(MainActivity.this, latest);
            }
            public void onNoRelease(){ setUpdate(Loc.t("Nothing released yet","아직 나온 버전 없음")); }
            public void onError(String msg){ setUpdate(""); toast(Loc.t("Couldn't check: ","확인하지 못했어요: ")+msg); }
        });
    }
    private void setUpdate(String t){ updateState=t; if(page==HOWTO) show(HOWTO,true); }

    private void changes(LinearLayout root){
        if(Loc.ko()) root.addView(k.body("원본 앱의 기록이라 영어예요."), k.wide(0));
        for(String[] e : Changelog.ENTRIES){
            root.addView(k.text(e[0].replace("  ·  ","   "), 13.5f, Kit.TEXT, true), k.wide(16));
            root.addView(k.body(e[1]), k.wide(5));
        }
    }
    private void legal(LinearLayout root){
        root.addView(k.body(privacyText()), k.wide(0));
        root.addView(k.heading(Loc.t("License","라이선스")), k.wide(24));
        root.addView(k.body(Loc.t("MIT License. Copyright (c) 2026 RvX. Original app: RvxDevLV/tft-overlay by @xanfiend. The full text is in the project's LICENSE file.",
            "MIT License. Copyright (c) 2026 RvX. 원본 앱은 @xanfiend의 RvxDevLV/tft-overlay예요. 전체 문구는 프로젝트의 LICENSE 파일에 있어요.")), k.wide(6));
        root.addView(k.body(Loc.t("Not made or endorsed by Riot Games.","라이엇 게임즈가 만들거나 보증한 앱이 아니에요.")), k.wide(10));
    }

    private static String privacyText(){
        return Loc.ko()
          ? "TFT Scryer는 기기 안에서만 실행됩니다. 계정, 분석 도구, 광고, 제3자 서비스가 없습니다. "
          + "고른 덱과 기록, 설정은 이 휴대폰에만 저장됩니다.\n\n"
          + "사용하는 것\n"
          + "•  다른 앱 위에 표시 — TFT 위에 목록과 창을 띄웁니다.\n"
          + "•  접근성 서비스 — 지금 버전에서는 쓰지 않습니다. 게임 화면을 읽거나 대신 누르지 않으니 켜지 마세요.\n"
          + "•  인터넷 — GitHub에만 접속합니다: 앱 업데이트 확인과 현재 세트 챔피언 데이터 받기. "
          + "그 외에는 아무것도 주고받지 않습니다. 오프라인에서도 완전히 동작하며 네트워크는 선택 사항입니다.\n\n"
          + "절대 하지 않는 것\n"
          + "•  원격 측정, 추적, 충돌 보고 없음.\n"
          + "•  다른 앱이나 개인 데이터 읽기 없음.\n"
          + "•  스크린샷, 게임 상태, 기기 정보를 어디로도 전송하지 않음.\n\n"
          + "프로젝트의 GitHub 릴리스에서만 설치해 주세요. 이 안내는 첫 화면의 개인정보와 라이선스에서 언제든 다시 볼 수 있습니다."
          : "TFT Scryer runs on your device. It has no accounts, no analytics, no ads, "
          + "and no third-party services. Your deck, records and settings are stored only on this phone.\n\n"
          + "WHAT IT USES\n"
          + "•  Draw over other apps — to show the list and its window on top of TFT.\n"
          + "•  Accessibility service — not used by this version. The app doesn't read the game's screen "
          + "or tap for you, so leave it off.\n"
          + "•  Internet — only to reach GitHub: to check for app updates and to fetch the current "
          + "set's champion data. Nothing else is ever sent or received. The app works fully offline; "
          + "the network is optional.\n\n"
          + "WHAT IT NEVER DOES\n"
          + "•  No telemetry, tracking, or crash reporting.\n"
          + "•  No reading other apps or your personal data.\n"
          + "•  No sending screenshots, game state, or device info anywhere.\n\n"
          + "Install only from the project's GitHub releases. You can re-read this any time from the "
          + "first screen.";
    }

    // First launch only: what the app uses and what it never does, before anything else.
    private void showFirstNotice(){
        ScrollView sv=new ScrollView(this);
        LinearLayout box=k.col(); box.setBackgroundColor(Kit.INK); box.setPadding(k.dp(22),k.dp(22),k.dp(22),k.dp(16));
        box.addView(k.text(Loc.t("Privacy and permissions","개인정보와 권한 안내"), 19, Kit.TEXT, true));
        box.addView(k.body(privacyText()), k.wide(14));
        sv.addView(box);
        final android.app.AlertDialog dlg=new android.app.AlertDialog.Builder(this).setView(sv).setCancelable(false).create();
        box.addView(k.button(Loc.t("I understand","확인했어요"), Kit.MAIN, new View.OnClickListener(){ public void onClick(View v){
            new Pool(MainActivity.this).setPrivacySeen(true); dlg.dismiss(); }}), k.wide(18));
        dlg.show();
    }

    private boolean canDraw(){ return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this); }
    private void toast(String m){ Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
