package com.xanfiend.tftoverlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The one place that decides how things look: colors, text sizes, buttons, icons.
 *
 * Color carries meaning, so there is little of it: the cost colors mark a
 * champion's cost, WARN marks a warning, GOOD marks something switched on. A
 * filled white shape is the one thing to look at. Everything else is quiet.
 * Sizes are in dp and follow the user's own size setting, so a larger system
 * font can't push the list over the board.
 */
final class Kit {
    static final int BASE  = 0xF717212B;   // window behind everything, nearly solid
    static final int INK   = 0xFF17212B;   // text on white
    static final int RAISED= 0xFF2A3A48;   // cards and buttons
    static final int LINE  = 0xFF40525F;
    static final int TEXT  = 0xFFF4F7F9;
    static final int SUB   = 0xFFBECAD3;
    static final int WARN  = 0xFFFFA184;
    static final int GOOD  = 0xFF7BD6A2;
    /** Champion cost colors, index = cost. */
    static final int[] COST = {0xFFBECAD3,0xFFA9B4BF,0xFF45B36B,0xFF56A3EE,0xFFC77BEA,0xFFF0B429,0xFFBECAD3,0xFFE8D9A0};
    static int cost(int c){ return COST[c>=0 && c<COST.length ? c : 0]; }

    final Context c;
    private final float density;
    final float scale;   // text and control scale: device size x the user's size step

    Kit(Context c, float userScale){
        this.c=c;
        density=c.getResources().getDisplayMetrics().density;
        scale=(isTablet(c) ? 1.2f : 1f)*userScale;
    }
    static boolean isTablet(Context c){ return c.getResources().getConfiguration().smallestScreenWidthDp>=600; }

    int dp(float v){ return Math.round(v*density); }
    /** dp that also grows with the size setting. */
    int sz(float v){ return Math.round(v*density*scale); }

    // ---- containers ----
    LinearLayout col(){ LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row(){
        LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL); l.setBaselineAligned(false); return l;
    }
    LinearLayout.LayoutParams wide(int topDp){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.topMargin=dp(topDp); return p; }
    LinearLayout.LayoutParams grow(int leftDp){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f); p.leftMargin=dp(leftDp); return p; }
    LinearLayout.LayoutParams wrap(int leftDp){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=dp(leftDp); return p; }
    LinearLayout.LayoutParams box(int w, int h, int leftDp){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h); p.leftMargin=dp(leftDp); return p; }
    View gap(){ return new View(c); }

    GradientDrawable fill(int color, float radiusDp){
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radiusDp)); return g;
    }
    GradientDrawable fill(int color, float radiusDp, int line){
        GradientDrawable g=fill(color, radiusDp); g.setStroke(Math.max(1,dp(1)), line); return g;
    }
    /** A background that answers a press. */
    static Drawable pressable(Drawable normal, Drawable pressed){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    // ---- text ----
    TextView text(String s, float size, int color, boolean bold){
        TextView t=new TextView(c); t.setText(s); t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size*density*scale);
        t.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setIncludeFontPadding(false);
        return t;
    }
    TextView line(String s, float size, int color, boolean bold){
        TextView t=text(s,size,color,bold); t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); return t;
    }
    TextView body(String s){
        TextView t=text(keepWords(s),13,SUB,false); t.setLineSpacing(0,1.25f);
        t.setContentDescription(s);
        return t;
    }
    /** Android breaks Korean lines between any two syllables, which splits words in
     *  half. A word joiner between them moves the break to the space instead. */
    static String keepWords(String s){
        StringBuilder b=new StringBuilder(s.length()*2);
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i); b.append(c);
            if(i+1<s.length() && !Character.isWhitespace(c) && !Character.isWhitespace(s.charAt(i+1))
                    && (hangul(c) || hangul(s.charAt(i+1)))) b.append('\u2060');
        }
        return b.toString();
    }
    private static boolean hangul(char c){ return c>=0xAC00 && c<=0xD7A3; }
    TextView heading(String s){ TextView t=text(s,15,TEXT,true); return t; }

    // ---- buttons ----
    static final int PLAIN=0, MAIN=1, CHOSEN=2, QUIET=3;
    TextView button(String label, int kind, View.OnClickListener l){
        TextView b=line(label, 14, kind==MAIN||kind==CHOSEN ? INK : TEXT, true);
        b.setGravity(Gravity.CENTER); b.setMinHeight(sz(44)); b.setPadding(dp(12),0,dp(12),0);
        b.setBackground(face(kind));
        b.setOnClickListener(l);
        return b;
    }
    Drawable face(int kind){
        if(kind==MAIN || kind==CHOSEN) return pressable(fill(TEXT,10), fill(SUB,10));
        if(kind==QUIET) return pressable(fill(0,10), fill(RAISED,10));
        return pressable(fill(0,10,0xFF7C8E9B), fill(RAISED,10,0xFF7C8E9B));
    }
    View iconButton(int icon, String what, View.OnClickListener l){
        LinearLayout b=new LinearLayout(c); b.setGravity(Gravity.CENTER);
        b.setBackground(face(QUIET)); b.setContentDescription(what); b.setOnClickListener(l);
        b.addView(new Icon(c, icon, TEXT), box(sz(22), sz(22), 0));
        b.setLayoutParams(box(sz(44), sz(44), 0));
        return b;
    }

    interface Pick { void pick(int v); }
    /** Side-by-side choices; the chosen one is white. */
    LinearLayout choices(String[] labels, int[] values, int now, final Pick cb){
        LinearLayout r=row(); r.setBackground(fill(RAISED,10)); r.setPadding(dp(3),dp(3),dp(3),dp(3));
        for(int i=0;i<labels.length;i++){
            final int v=values[i]; boolean on=v==now;
            TextView b=line(labels[i], 13, on?INK:TEXT, on);
            b.setGravity(Gravity.CENTER); b.setMinHeight(sz(40)); b.setPadding(dp(4),0,dp(4),0);
            b.setBackground(on ? fill(TEXT,8) : pressable(fill(0,8), fill(LINE,8)));
            b.setSelected(on);
            b.setOnClickListener(new View.OnClickListener(){ public void onClick(View w){ cb.pick(v); }});
            r.addView(b, grow(0));
        }
        return r;
    }

    /** A settings row: what it is on the left, the state or arrow on the right. */
    LinearLayout menuRow(String title, String hint, String state, boolean arrow, View.OnClickListener l){
        LinearLayout r=row(); r.setMinimumHeight(sz(52)); r.setPadding(dp(2),dp(8),dp(2),dp(8));
        LinearLayout t=col();
        TextView a=text(title, 15, TEXT, true); t.addView(a);
        if(hint!=null){ TextView h=text(keepWords(hint), 12.5f, SUB, false); h.setLineSpacing(0,1.2f); h.setContentDescription(hint); t.addView(h, wide(3)); }
        r.addView(t, grow(0));
        if(state!=null) r.addView(line(state, 13, SUB, false), wrap(12));
        if(arrow) r.addView(new Icon(c, Icon.NEXT, SUB), box(sz(14), sz(14), 8));
        if(l!=null){ r.setOnClickListener(l); r.setBackground(pressable(fill(0,8), fill(RAISED,8))); }
        return r;
    }
    View rule(){ View v=new View(c); v.setBackgroundColor(LINE); v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1,dp(1)))); return v; }

    /** Older screens were written with tiny grey text and thin buttons. This brings a
     *  finished view tree up to the same standard: readable size, real tap targets,
     *  no glow. */
    void tidy(View v){
        if(v instanceof TextView){
            TextView t=(TextView)v;
            float px=t.getTextSize(), min=12.5f*density*scale;
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(min, px*Math.min(1.1f,scale)));
            t.setShadowLayer(0,0,0,0); t.setLetterSpacing(0);
            if(t.hasOnClickListeners()){ t.setMinHeight(sz(44)); t.setGravity(t.getGravity()|Gravity.CENTER_VERTICAL); }
        } else if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            if(g.hasOnClickListeners()) g.setMinimumHeight(sz(44));
            for(int i=0;i<g.getChildCount();i++) tidy(g.getChildAt(i));
        }
    }

    /** Line icons, drawn so they look the same on every phone. */
    static final class Icon extends View {
        static final int CLOSE=1, NEXT=2, CHECK=3, ALERT=4, GRIP=5, BACK=6;
        private final int kind; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Context c, int kind, int color){
            super(c); this.kind=kind; p.setColor(color); p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(), h=getHeight(), s=Math.min(w,h), x0=(w-s)/2, y0=(h-s)/2;
            p.setStrokeWidth(s*0.11f); p.setStyle(Paint.Style.STROKE);
            float a=s*0.18f, b=s*0.82f, m=s*0.5f;
            c.save(); c.translate(x0,y0);
            Path q=new Path();
            switch(kind){
                case CLOSE: c.drawLine(a,a,b,b,p); c.drawLine(b,a,a,b,p); break;
                case NEXT:  q.moveTo(s*0.35f,a); q.lineTo(s*0.68f,m); q.lineTo(s*0.35f,b); c.drawPath(q,p); break;
                case BACK:  q.moveTo(s*0.65f,a); q.lineTo(s*0.32f,m); q.lineTo(s*0.65f,b); c.drawPath(q,p); break;
                case CHECK: q.moveTo(a,s*0.54f); q.lineTo(s*0.42f,s*0.76f); q.lineTo(b,s*0.28f); c.drawPath(q,p); break;
                case ALERT: c.drawCircle(m,m,s*0.4f,p); c.drawLine(m,s*0.3f,m,s*0.55f,p); c.drawPoint(m,s*0.71f,p); break;
                case GRIP: c.drawLine(s*0.05f,s*0.34f,s*0.95f,s*0.34f,p); c.drawLine(s*0.05f,s*0.68f,s*0.95f,s*0.68f,p); break;
                default:
            }
            c.restore();
        }
    }
}
