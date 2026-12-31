package com.xanfiend.tftoverlay;

import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * The list that stays beside the board, and the card that opens when a row is
 * tapped. It shows the deck picked before the game and reads nothing from it.
 */
final class SideList {
    private final OverlayService s;
    private Kit k;
    private LinearLayout root;
    private String drawn="";
    View pop; private WindowManager.LayoutParams popLp;
    private String popName=""; private long popClosedAt;

    SideList(OverlayService s){ this.s=s; }

    int width(){ return k.sz(132); }
    private int rowH(){ return Math.round(k.dp(Kit.isTablet(s)?49:43)*s.pool.getListScalePct()/100f); }
    private int capH(){ return k.sz(24); }
    private int footH(){ return k.sz(44); }

    View build(){
        k=s.kit();
        root=new LinearLayout(s); root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(k.fill(Kit.BASE,12)); root.setClipToOutline(true);
        root.setForeground(k.fill(0,12,Kit.LINE));   // an edge, so a dark board doesn't swallow it
        drawn=""; refresh();
        return root;
    }

    /** Default spot, in screen pixels. */
    int[] home(int w, int h){ return new int[]{ ListSpot.x(w,h,width(),k.dp(8)), ListSpot.y(w,h) }; }

    void refresh(){
        if(root==null) return;
        List<Deck.Unit> deck=s.deck.list();
        int[] scr=s.screen();
        int fit=s.pool.getListRows();
        if(fit<=0) fit=ListSpot.rows(scr[1], ListSpot.y(scr[0],scr[1]), rowH(), capH()+footH(), k.dp(6));
        String sig=Deck.write(deck)+s.deck.title()+fit+popName+Loc.ko();
        if(sig.equals(drawn)) return;
        drawn=sig;
        root.removeAllViews();
        root.addView(caption(), new LinearLayout.LayoutParams(width(), capH()));
        if(deck.isEmpty()) root.addView(empty(), new LinearLayout.LayoutParams(width(), rowH()*2));
        else {
            LinearLayout rows=k.col();
            for(Deck.Unit u : deck) rows.addView(row(u), new LinearLayout.LayoutParams(width(), rowH()));
            ScrollView sv=new ScrollView(s); sv.setVerticalScrollBarEnabled(false); sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sv.addView(rows);
            root.addView(sv, new LinearLayout.LayoutParams(width(), rowH()*Math.min(fit, deck.size())));
        }
        LinearLayout foot=k.row(); foot.setBackgroundColor(Kit.RAISED);
        foot.addView(footButton(Loc.t("Items","조합표"), OverlayService.TAB_ITEMS), new LinearLayout.LayoutParams(0,-1,1f));
        View line=new View(s); line.setBackgroundColor(Kit.LINE); foot.addView(line, new LinearLayout.LayoutParams(Math.max(1,k.dp(1)), k.sz(24)));
        foot.addView(footButton(Loc.t("All ","전체 ")+(deck.isEmpty()?"":deck.size()), OverlayService.TAB_DECK), new LinearLayout.LayoutParams(0,-1,1f));
        root.addView(foot, new LinearLayout.LayoutParams(width(), footH()));
    }

    // Title strip. Hold and move it to put the list somewhere else.
    private View caption(){
        LinearLayout c=k.row(); c.setPadding(k.sz(10),0,k.sz(10),0);
        String t=s.deck.title();
        c.addView(k.line(t.isEmpty()?Loc.t("My deck","내 덱"):t, 12, Kit.SUB, false), k.grow(0));
        c.addView(new Kit.Icon(s, Kit.Icon.GRIP, Kit.SUB), k.box(k.sz(16), k.sz(12), 6));
        c.setContentDescription(Loc.t("Move the list","목록 옮기기"));
        c.setOnTouchListener(s.listDrag());
        return c;
    }
    private View empty(){
        LinearLayout e=k.col(); e.setGravity(Gravity.CENTER); e.setPadding(k.dp(8),0,k.dp(8),0);
        TextView a=k.text(Loc.t("Pick champions","챔피언 고르기"), 14, Kit.INK, true);
        a.setGravity(Gravity.CENTER); a.setMinHeight(k.sz(44)); a.setBackground(k.face(Kit.MAIN));
        e.addView(a, new LinearLayout.LayoutParams(-1,-2));
        View.OnClickListener open=new View.OnClickListener(){ public void onClick(View v){ s.openPanel(OverlayService.TAB_DECK); }};
        a.setOnClickListener(open); e.setOnClickListener(open);
        return e;
    }
    private View row(final Deck.Unit u){
        boolean lead=u.role==Deck.CARRY, open=u.name.equals(popName);
        LinearLayout r=k.row();
        int bg=lead?Kit.TEXT:open?Kit.RAISED:0;
        r.setBackground(Kit.pressable(k.fill(bg,0), k.fill(lead?Kit.SUB:Kit.LINE,0)));
        TextView cost=k.line(""+u.cost(), 13, Kit.INK, true); cost.setGravity(Gravity.CENTER);
        cost.setBackgroundColor(Kit.cost(u.cost()));
        r.addView(cost, new LinearLayout.LayoutParams(k.sz(18), -1));
        LinearLayout t=k.col(); t.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout top=k.row();
        top.addView(k.line(SetData.label(u.name), 15, lead?Kit.INK:Kit.TEXT, true), k.grow(0));
        top.addView(k.line(Loc.t(u.stars+"★", u.stars+"성"), 13, lead?Kit.INK:Kit.TEXT, true), k.wrap(4));
        t.addView(top, k.wide(0));
        t.addView(k.line(u.line(), 12, lead?0xFF43525E:Kit.SUB, false), k.wide(0));
        LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-1,1f); tl.leftMargin=k.sz(8); tl.rightMargin=k.sz(9);
        r.addView(t, tl);
        r.setContentDescription(SetData.label(u.name)+", "+u.cost()+Loc.t(" cost, goal ","코스트, 목표 ")+u.stars+Loc.t(" star, ","성, ")+u.line());
        r.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            int[] at=new int[2]; v.getLocationOnScreen(at);
            openPop(u.name, at[1]);
        }});
        return r;
    }
    private View footButton(String label, final int tab){
        LinearLayout b=k.row(); b.setGravity(Gravity.CENTER);
        b.setBackground(Kit.pressable(k.fill(0,0), k.fill(Kit.LINE,0)));
        b.addView(k.line(label, 14, Kit.TEXT, true), k.wrap(0));
        b.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ s.togglePanel(tab); }});
        return b;
    }

    // ---- the card for one champion ----
    void openPop(String name, int rowTop){
        // the tap that closed this same card also lands on the row: treat it as "close"
        boolean again=name.equals(popName) || (name.equals(lastPop) && android.os.SystemClock.uptimeMillis()-popClosedAt<300);
        closePop();
        s.closePanel();
        final Deck.Unit u=s.deck.find(name);
        if(again || u==null) return;
        popName=name;
        View v=card(u);
        int[] scr=s.screen(); int w=Math.min(k.sz(320), scr[0]-k.dp(16));
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(scr[1], View.MeasureSpec.AT_MOST));
        int h=v.getMeasuredHeight();
        popLp=s.window(w, -2);
        popLp.x=s.beside(w); 
        popLp.y=Math.max(k.dp(8), Math.min(rowTop, scr[1]-h-k.dp(8)));
        v.setOnTouchListener(new View.OnTouchListener(){ public boolean onTouch(View x, MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_OUTSIDE){ closePop(); return true; } return false; }});
        pop=v;
        try{ s.wm.addView(pop, popLp); }catch(Exception e){ pop=null; popName=""; }
        refresh();
    }
    private String lastPop="";
    void closePop(){
        if(pop!=null){ try{ s.wm.removeView(pop); }catch(Exception e){} pop=null; popClosedAt=android.os.SystemClock.uptimeMillis(); }
        if(!popName.isEmpty()){ lastPop=popName; popName=""; refresh(); }
    }
    private View card(final Deck.Unit u){
        LinearLayout c=k.col(); c.setBackground(k.fill(Kit.BASE,14, Kit.LINE)); c.setPadding(k.sz(14),k.sz(6),k.sz(6),k.sz(14));
        LinearLayout h=k.row();
        h.addView(k.line(SetData.label(u.name), 19, Kit.TEXT, true), k.wrap(0));
        TextView tag=k.line(Loc.t(u.cost()+"-cost", u.cost()+"코스트"), 12.5f, Kit.INK, true);
        tag.setBackground(k.fill(Kit.cost(u.cost()),6)); tag.setPadding(k.dp(7),k.dp(3),k.dp(7),k.dp(3));
        h.addView(tag, k.wrap(8)); h.addView(k.gap(), new LinearLayout.LayoutParams(0,1,1f));
        h.addView(k.iconButton(Kit.Icon.CLOSE, Loc.t("Close","닫기"), new View.OnClickListener(){ public void onClick(View v){ closePop(); }}));
        c.addView(h, k.wide(0));
        LinearLayout b=k.col(); b.setPadding(0,0,k.sz(8),0);
        String goal=Loc.t("Goal: "+u.stars+"-star", "목표 "+u.stars+"성");
        b.addView(k.text(u.role==Deck.NONE?goal:Deck.roleName(u.role)+", "+goal, 14, Kit.TEXT, false), k.wide(0));
        for(String it : u.items){
            LinearLayout r=k.row();
            r.addView(k.line(ItemData.label(it), 14, Kit.TEXT, true), k.grow(0));
            r.addView(k.line(ItemData.recipe(it), 13, Kit.SUB, false), k.wrap(10));
            b.addView(r, k.wide(9));
        }
        if(!u.note.isEmpty()) b.addView(k.body(u.note), k.wide(10));
        if(u.items.isEmpty() && u.note.isEmpty())
            b.addView(k.body(Loc.t("No items or note yet.","아직 넣은 아이템이나 메모가 없어요.")), k.wide(8));
        b.addView(k.button(Loc.t("Edit","고치기"), Kit.PLAIN, new View.OnClickListener(){ public void onClick(View v){
            closePop(); s.deckPage.edit(u.name); s.openPanel(OverlayService.TAB_DECK); }}), k.wide(14));
        c.addView(b, k.wide(0));
        return c;
    }
}
