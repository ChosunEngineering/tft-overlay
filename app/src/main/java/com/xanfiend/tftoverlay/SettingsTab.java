package com.xanfiend.tftoverlay;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** The overlay's settings: how the list looks and where it sits. */
final class SettingsTab {
    private final OverlayService s;
    SettingsTab(OverlayService s){ this.s=s; }

    void build(LinearLayout root, Kit k){
        final Pool p=s.pool;
        boolean ko=Loc.ko();
        root.addView(k.heading(Loc.t("List beside the board","게임 옆 목록")), k.wide(0));
        label(root,k,Loc.t("Text and list size","글씨와 목록 크기"));
        root.addView(k.choices(ko?new String[]{"작게","보통","크게","더 크게"}:new String[]{"Small","Normal","Large","Larger"}, new int[]{88,100,115,130}, p.getListScalePct(),
            new Kit.Pick(){ public void pick(int v){ p.setListScalePct(v); s.rebuildList(); s.showPanel(); }}), k.wide(6));
        label(root,k,Loc.t("Rows shown at once","한 번에 보이는 줄"));
        root.addView(k.choices(ko?new String[]{"화면에 맞게","3줄","5줄","8줄"}:new String[]{"Fit the screen","3","5","8"}, new int[]{0,3,5,8}, p.getListRows(),
            new Kit.Pick(){ public void pick(int v){ p.setListRows(v); s.rebuildList(); s.showPanel(); }}), k.wide(6));
        label(root,k,Loc.t("Width of this window","이 창의 너비"));
        root.addView(k.choices(ko?new String[]{"좁게","보통","넓게"}:new String[]{"Narrow","Normal","Wide"}, new int[]{75,100,130}, p.getPanelSizePct(),
            new Kit.Pick(){ public void pick(int v){ p.setPanelSizePct(v); s.showPanel(); }}), k.wide(6));
        label(root,k,Loc.t("How solid the windows are","창 진하기"));
        SeekBar a=new SeekBar(s); a.setMax(60); a.setProgress(Math.max(0,Math.round(p.getAlpha()*100)-40));
        a.setProgressTintList(android.content.res.ColorStateList.valueOf(Kit.TEXT));
        a.setThumbTintList(android.content.res.ColorStateList.valueOf(Kit.TEXT));
        a.setMinimumHeight(k.sz(44)); a.setPadding(k.dp(14),0,k.dp(14),0);
        a.setContentDescription(Loc.t("How solid the windows are","창 진하기"));
        a.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b, int v, boolean user){ if(user){ p.setAlpha((v+40)/100f); s.applyAlpha(); } }
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
        });
        root.addView(a, k.wide(2));
        label(root,k,Loc.t("Close this window by itself","안 만지면 창 닫기"));
        root.addView(k.choices(ko?new String[]{"15초","30초","45초","안 닫음"}:new String[]{"15 s","30 s","45 s","Never"}, new int[]{15,30,45,0}, p.getPanelTimeout(),
            new Kit.Pick(){ public void pick(int v){ p.setPanelTimeout(v); s.schedulePanelDismiss(); s.showPanel(); }}), k.wide(6));
        root.addView(k.menuRow(Loc.t("Put the list back","목록을 처음 자리로"), Loc.t("Hold the strip at the top of the list to move it.","목록 맨 윗줄을 누른 채 끌면 옮길 수 있어요."), null, true,
            new View.OnClickListener(){ public void onClick(View v){ s.resetListPosition(); s.showPanel(); }}), k.wide(10));
        root.addView(k.rule());
        root.addView(k.menuRow(Loc.t("Switch the overlay off","오버레이 끄기"), null, null, true,
            new View.OnClickListener(){ public void onClick(View v){ s.stopSelf(); }}));

        TextView ver=k.line(OverlayService.APP_VERSION, 12.5f, Kit.SUB, false); ver.setMinHeight(k.sz(44)); ver.setGravity(android.view.Gravity.CENTER);
        root.addView(ver, k.wide(14));
    }
    private void label(LinearLayout root, Kit k, String t){ root.addView(k.text(t, 13, Kit.SUB, false), k.wide(14)); }
}
