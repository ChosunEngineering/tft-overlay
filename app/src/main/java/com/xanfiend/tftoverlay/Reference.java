package com.xanfiend.tftoverlay;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pages that are pure reference and need no game on screen: item recipes, traits,
 * the early game, positioning. The app's own screen and the overlay's guide tab
 * both show them, so they only know the small Host below.
 */
final class Reference {
    interface Host {
        /** Build the page again after a choice changed. */
        void rebuild();
        /** Room for two columns. */
        boolean wide();
    }
    private final Host s;
    private final boolean[] held = new boolean[11]; // component index 1-10
    private String openTrait = "";
    Reference(Host s){ this.s = s; }

    // Pick components: one shows everything it goes into, several show what they make together.
    void items(LinearLayout root, Kit k){
        int n=0, only=0;
        for(int i=1;i<=10;i++) if(held[i]){ n++; only=i; }
        root.addView(k.body(Loc.t("Tap the components you have to see only what they make.", "가진 재료를 누르면 만들 수 있는 아이템만 남아요.")), k.wide(0));
        for(int r=0;r<2;r++){
            LinearLayout row=k.row();
            for(int j=0;j<5;j++){
                final int i=r*5+j+1;
                TextView b=k.button(ItemData.shortName(i), held[i]?Kit.CHOSEN:Kit.PLAIN, new View.OnClickListener(){ public void onClick(View v){
                    held[i]=!held[i]; s.rebuild(); }});
                b.setPadding(0,0,0,0); b.setSelected(held[i]); b.setContentDescription(ItemData.component(i));
                row.addView(b, k.grow(j==0?0:6));
            }
            root.addView(row, k.wide(r==0?10:6));
        }
        LinearLayout list=k.col();
        int cols=0; LinearLayout row=null;
        int perRow=s.wide() ? 2 : 1;
        for(int a=1;a<=10;a++) for(int b=a;b<=10;b++){
            boolean show = n==0 || (n==1 ? (a==only||b==only) : (a!=b && held[a] && held[b]));
            if(!show) continue;
            if(cols%perRow==0){ row=k.row(); list.addView(row, k.wide(cols==0?0:6)); }
            row.addView(recipe(k, a, b), k.grow(cols%perRow==0?0:6)); cols++;
        }
        while(cols%perRow!=0){ row.addView(k.gap(), k.grow(6)); cols++; }
        root.addView(list, k.wide(14));
        if(n>0) root.addView(k.button(Loc.t("Clear", "선택 지우기"), Kit.QUIET, new View.OnClickListener(){ public void onClick(View v){
            java.util.Arrays.fill(held,false); s.rebuild(); }}), k.wide(8));
    }
    private View recipe(Kit k, int a, int b){
        LinearLayout c=k.col(); c.setBackground(k.fill(Kit.RAISED,10)); c.setPadding(k.dp(12),k.dp(9),k.dp(12),k.dp(9));
        c.addView(k.line(ItemData.label(ItemData.COMBOS[a][b]), 15, Kit.TEXT, true));
        c.addView(k.line(ItemData.shortName(a)+" + "+ItemData.shortName(b), 12.5f, Kit.SUB, false), k.wide(3));
        return c;
    }

    // Traits: name and the counts that switch it on. The effect text only exists in
    // English in the data, so on a Korean phone it stays folded until asked for.
    void traits(LinearLayout root, Kit k){
        for(String[] tr : TraitData.TRAITS){
            final String key=tr[0];
            String ko=Loc.ko() ? TraitData.koName(key) : null;
            boolean open=!Loc.ko() || key.equals(openTrait);
            LinearLayout row=k.menuRow(ko==null?key:ko, open?tr[2]:null, "—".equals(tr[1])?"":tr[1], false,
                !Loc.ko()?null:new View.OnClickListener(){ public void onClick(View v){ openTrait=key.equals(openTrait)?"":key; s.rebuild(); }});
            root.addView(row);
            root.addView(k.rule());
        }
        if(Loc.ko()){
            TextView t=k.body("이름을 누르면 효과가 영어로 나와요. 한국어 설명은 아직 없어요."); t.setGravity(Gravity.CENTER);
            root.addView(t, k.wide(12));
        }
    }

    // The usual arc of a game and what to do with early items. `stage` marks the
    // card for the stage the game is in; 0 when unknown.
    void opening(LinearLayout root, Kit k, int stage){
        String[][] ph=OpenerData.phases();
        int now=stage<1 ? -1 : Math.min(stage-1, ph.length-1);
        for(int i=0;i<ph.length;i++) root.addView(card(k, ph[i][0], ph[i][1], i==now), k.wide(i==0?0:8));
        root.addView(k.heading(Loc.t("Which items to finish first", "먼저 완성할 아이템")), k.wide(24));
        for(String[] r : OpenerData.slams()) root.addView(pair(k, r[0], r[1]), k.wide(12));
        root.addView(k.heading(Loc.t("Worth remembering", "기억할 것")), k.wide(24));
        for(String p : OpenerData.principles()) root.addView(k.body(p), k.wide(10));
    }

    void positions(LinearLayout root, Kit k){
        String[][] tips=OpenerData.positions();
        for(int i=0;i<tips.length;i++) root.addView(card(k, tips[i][0], tips[i][1], false), k.wide(i==0?0:8));
    }

    private View card(Kit k, String title, String body, boolean now){
        LinearLayout c=k.col(); c.setBackground(k.fill(Kit.RAISED,12)); c.setPadding(k.dp(14),k.dp(12),k.dp(14),k.dp(13));
        LinearLayout h=k.row();
        h.addView(k.text(title, 15, Kit.TEXT, true), k.grow(0));
        if(now){
            TextView t=k.line(Loc.t("now", "지금"), 12, Kit.INK, true);
            t.setBackground(k.fill(Kit.TEXT,6)); t.setPadding(k.dp(8),k.dp(3),k.dp(8),k.dp(3));
            h.addView(t, k.wrap(8));
        }
        c.addView(h, k.wide(0)); c.addView(k.body(body), k.wide(6));
        return c;
    }
    private View pair(Kit k, String title, String body){
        LinearLayout r=k.row(); r.setGravity(Gravity.TOP);
        r.addView(k.text(title, 13.5f, Kit.TEXT, true), k.box(k.sz(104), -2, 0));
        r.addView(k.body(body), k.grow(12));
        return r;
    }
}
