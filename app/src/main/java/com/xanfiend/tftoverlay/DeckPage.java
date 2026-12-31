package com.xanfiend.tftoverlay;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/**
 * Pick and edit the deck. Three views in one page: the deck, the champion picker
 * and one champion's details. The app's own screen and the overlay both use it;
 * notes can only be typed in the app, because the overlay never takes the keyboard
 * away from the game.
 */
final class DeckPage {
    private final Reference.Host host;
    private final Deck deck;
    private final boolean canType;
    private boolean picking;
    private String editing="";
    private int cost=0;
    private boolean clearArmed;

    DeckPage(Reference.Host host, Deck deck, boolean canType){ this.host=host; this.deck=deck; this.canType=canType; }

    void edit(String name){ editing=name; picking=false; }
    void home(){ editing=""; picking=false; clearArmed=false; }
    /** Step back inside the page; false when already at the deck. */
    boolean back(){ if(editing.isEmpty() && !picking) return false; home(); host.rebuild(); return true; }

    void build(LinearLayout root, Kit k){
        Deck.Unit u=editing.isEmpty() ? null : deck.find(editing);
        if(u!=null) details(root,k,u);
        else if(picking) picker(root,k);
        else overview(root,k);
    }

    // ---- the deck ----
    private void overview(LinearLayout root, final Kit k){
        final List<Deck.Unit> l=deck.list();
        if(canType){
            root.addView(k.text(Loc.t("Deck name","덱 이름"), 13, Kit.SUB, false), k.wide(0));
            root.addView(field(k, deck.title(), Loc.t("Shown above the list","목록 위에 보여요"), 16, new Typed(){ public void set(String v){ deck.setTitle(v); }}), k.wide(6));
        }
        if(l.isEmpty()){
            root.addView(k.heading(Loc.t("Pick the champions you plan to play","이번 게임에 모을 챔피언을 골라 주세요")), k.wide(canType?20:4));
            root.addView(k.body(Loc.t("They stay beside the board during the game, with their items.","고른 챔피언과 아이템이 게임하는 동안 보드 옆에 떠 있어요.")), k.wide(6));
            root.addView(k.button(Loc.t("Pick champions","챔피언 고르기"), Kit.MAIN, new View.OnClickListener(){ public void onClick(View v){ picking=true; host.rebuild(); }}), k.wide(14));
            return;
        }
        LinearLayout h=k.row();
        h.addView(k.heading(Loc.t(l.size()+" champions","챔피언 "+l.size()+"명")), k.grow(0));
        h.addView(k.button(Loc.t("Add or remove","넣고 빼기"), Kit.PLAIN, new View.OnClickListener(){ public void onClick(View v){ picking=true; host.rebuild(); }}), k.wrap(8));
        root.addView(h, k.wide(canType?20:0));
        int per=host.wide()?2:1; LinearLayout row=null;
        for(int i=0;i<l.size();i++){
            if(i%per==0){ row=k.row(); root.addView(row, k.wide(8)); }
            row.addView(unitCard(k, l.get(i)), k.grow(i%per==0?0:8));
        }
        if(l.size()%per!=0) row.addView(k.gap(), k.grow(8));
        root.addView(k.button(clearArmed?Loc.t("Tap again to clear the deck","한 번 더 누르면 덱을 비워요"):Loc.t("Clear the deck","덱 비우기"), clearArmed?Kit.PLAIN:Kit.QUIET,
            new View.OnClickListener(){ public void onClick(View v){
                if(clearArmed){ deck.clear(); clearArmed=false; } else clearArmed=true;
                host.rebuild();
            }}), k.wide(14));
    }
    private View unitCard(Kit k, final Deck.Unit u){
        LinearLayout c=k.row(); c.setMinimumHeight(k.sz(56));
        c.setBackground(Kit.pressable(k.fill(Kit.RAISED,10), k.fill(Kit.LINE,10))); c.setPadding(k.dp(10),k.dp(8),k.dp(12),k.dp(8));
        c.addView(costBox(k,u.cost()));
        LinearLayout t=k.col();
        t.addView(k.line(SetData.label(u.name), 15.5f, Kit.TEXT, true));
        StringBuilder b=new StringBuilder(u.role==Deck.NONE?"":Deck.roleName(u.role));
        if(!u.items.isEmpty()){ if(b.length()>0) b.append(", "); b.append(u.line()); }
        t.addView(k.line(b.length()==0?Loc.t("Tap to add items","눌러서 아이템 넣기"):b.toString(), 12.5f, Kit.SUB, false), k.wide(4));
        c.addView(t, k.grow(10));
        c.addView(k.line(Loc.t(u.stars+"★",u.stars+"성"), 14, Kit.TEXT, true), k.wrap(8));
        c.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ edit(u.name); host.rebuild(); }});
        return c;
    }
    private View costBox(Kit k, int c){
        TextView t=k.line(""+c, 13, Kit.INK, true); t.setGravity(Gravity.CENTER); t.setBackground(k.fill(Kit.cost(c),6));
        t.setLayoutParams(k.box(k.sz(24), k.sz(24), 0)); return t;
    }

    // ---- picker ----
    private void picker(LinearLayout root, final Kit k){
        root.addView(topRow(k, Loc.t("Champions "+deck.size()+"/"+Deck.MAX,"챔피언 고르기 "+deck.size()+"/"+Deck.MAX), true), k.wide(0));
        java.util.List<String> lab=new java.util.ArrayList<>(); java.util.List<Integer> val=new java.util.ArrayList<>();
        lab.add(Loc.t("All","전체")); val.add(0);
        for(int c=1;c<SetData.CHAMPS.length;c++) if(SetData.CHAMPS[c].length>0){ lab.add(Loc.t(""+c,c+"코")); val.add(c); }
        int[] v=new int[val.size()]; for(int i=0;i<v.length;i++) v[i]=val.get(i);
        root.addView(k.choices(lab.toArray(new String[0]), v, cost, new Kit.Pick(){ public void pick(int x){ cost=x; host.rebuild(); }}), k.wide(8));
        int per=host.wide()?5:3;
        for(int c=1;c<SetData.CHAMPS.length;c++){
            if((cost!=0 && cost!=c) || SetData.CHAMPS[c].length==0) continue;
            LinearLayout h=k.row(); h.addView(costBox(k,c)); h.addView(k.line(Loc.t(c+"-cost",c+"코스트"), 14, Kit.TEXT, true), k.wrap(8));
            root.addView(h, k.wide(16));
            LinearLayout row=null; int i=0;
            for(final String n : SetData.CHAMPS[c]){
                if(i%per==0){ row=k.row(); root.addView(row, k.wide(i==0?8:6)); }
                boolean on=deck.has(n);
                TextView b=k.button(SetData.label(n), on?Kit.CHOSEN:Kit.PLAIN, new View.OnClickListener(){ public void onClick(View w){
                    if(!deck.toggle(n)) { ((TextView)w).setText(Loc.t("Deck is full","12명까지예요")); return; }
                    host.rebuild();
                }});
                b.setPadding(k.dp(4),0,k.dp(4),0); b.setMaxLines(2); b.setSelected(on);
                if(!on) b.setBackground(Kit.pressable(k.fill(Kit.RAISED,10), k.fill(Kit.LINE,10)));
                row.addView(b, k.grow(i%per==0?0:6)); i++;
            }
            while(i%per!=0){ row.addView(k.gap(), k.grow(6)); i++; }
        }
    }
    private View topRow(final Kit k, String title, boolean done){
        LinearLayout h=k.row();
        // the app's own page already has a back arrow above this row
        if(!canType) h.addView(k.iconButton(Kit.Icon.BACK, Loc.t("Back","뒤로"), new View.OnClickListener(){ public void onClick(View v){ back(); }}));
        h.addView(k.line(title, 16, Kit.TEXT, true), k.grow(canType?0:4));
        if(done) h.addView(k.button(Loc.t("Done","다 골랐어요"), Kit.MAIN, new View.OnClickListener(){ public void onClick(View v){ back(); }}), k.wrap(8));
        return h;
    }

    // ---- one champion ----
    private void details(LinearLayout root, final Kit k, final Deck.Unit u){
        root.addView(topRow(k, SetData.label(u.name)+"  "+Loc.t(u.cost()+"-cost",u.cost()+"코스트"), true), k.wide(0));
        root.addView(k.text(Loc.t("Part in the deck","맡은 역할"), 13, Kit.SUB, false), k.wide(12));
        String[] rl=new String[Deck.ROLES.length]; for(int i=0;i<rl.length;i++) rl[i]=Deck.roleName(Deck.ROLES[i]);
        root.addView(k.choices(rl, Deck.ROLES, u.role, new Kit.Pick(){ public void pick(int v){ u.role=u.role==v?Deck.NONE:v; deck.save(); host.rebuild(); }}), k.wide(6));
        root.addView(k.text(Loc.t("Star to aim for","목표 별"), 13, Kit.SUB, false), k.wide(14));
        root.addView(k.choices(Loc.ko()?new String[]{"1성","2성","3성"}:new String[]{"1★","2★","3★"}, new int[]{1,2,3}, u.stars, new Kit.Pick(){ public void pick(int v){ u.stars=v; deck.save(); host.rebuild(); }}), k.wide(6));
        root.addView(k.text(Loc.t("Items, up to 3","아이템, 3개까지"), 13, Kit.SUB, false), k.wide(14));
        for(final String it : u.items){
            LinearLayout r=k.row(); r.setBackground(k.fill(Kit.RAISED,10)); r.setPadding(k.dp(12),0,0,0);
            r.addView(k.line(ItemData.label(it), 14.5f, Kit.TEXT, true), k.grow(0));
            r.addView(k.line(ItemData.recipe(it), 13, Kit.SUB, false), k.wrap(8));
            r.addView(k.iconButton(Kit.Icon.CLOSE, Loc.t("Take out ","빼기 ")+ItemData.label(it), new View.OnClickListener(){ public void onClick(View v){ deck.toggleItem(u,it); host.rebuild(); }}));
            root.addView(r, k.wide(6));
        }
        if(canType){
            root.addView(k.text(Loc.t("Note","메모"), 13, Kit.SUB, false), k.wide(14));
            root.addView(field(k, u.note, Loc.t("For example: back left corner","예: 뒷줄 왼쪽 구석"), 60, new Typed(){ public void set(String v){ u.note=v.trim(); deck.save(); }}), k.wide(6));
        } else if(!u.note.isEmpty()) root.addView(k.body(u.note), k.wide(14));
        if(u.items.size()<Deck.MAX_ITEMS){
            root.addView(k.text(Loc.t("Tap to add an item","눌러서 아이템 넣기"), 13, Kit.SUB, false), k.wide(16));
            int per=host.wide()?4:2, i=0; LinearLayout row=null;
            for(final String it : ItemData.fullItems()){
                if(u.items.contains(it)) continue;
                if(i%per==0){ row=k.row(); root.addView(row, k.wide(6)); }
                TextView b=k.button(ItemData.label(it), Kit.PLAIN, new View.OnClickListener(){ public void onClick(View v){ deck.toggleItem(u,it); host.rebuild(); }});
                b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, k.sz(13)); b.setPadding(k.dp(4),0,k.dp(4),0);
                b.setBackground(Kit.pressable(k.fill(Kit.RAISED,10), k.fill(Kit.LINE,10)));
                row.addView(b, k.grow(i%per==0?0:6)); i++;
            }
            while(i%per!=0){ row.addView(k.gap(), k.grow(6)); i++; }
        }
        root.addView(k.button(Loc.t("Take out of the deck","덱에서 빼기"), Kit.QUIET, new View.OnClickListener(){ public void onClick(View v){ deck.toggle(u.name); home(); host.rebuild(); }}), k.wide(18));
    }

    private interface Typed { void set(String v); }
    private EditText field(Kit k, String now, String hint, int max, final Typed t){
        EditText e=new EditText(k.c); e.setText(now); e.setHint(hint);
        e.setTextColor(Kit.TEXT); e.setHintTextColor(0xFF9DADB8);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, k.sz(15)); e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        e.setBackground(k.fill(Kit.RAISED,10)); e.setPadding(k.dp(12),0,k.dp(12),0); e.setMinHeight(k.sz(48));
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){} public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){ t.set(s.toString()); }
        });
        return e;
    }
}
