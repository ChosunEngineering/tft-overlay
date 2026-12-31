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
import static com.xanfiend.tftoverlay.OverlayService.*;

/** Shared drawing helpers for the panels (boxes, section headers, press feedback, option rows). Moved out of OverlayService unchanged; state it shares stays on the service (s). */
final class Ui {
    private final OverlayService s;
    Ui(OverlayService s){ this.s = s; }


    // Everything here draws with Kit's shapes, so the live tools match the other pages.
    float ts(float sp){ return sp; }

    Drawable box(int c,int r,int sc,int sw){
        return Kit.pressable(shape(c,r,sc,sw), shape(shade(c,1.35f),r,sc,sw));
    }
    private GradientDrawable shape(int c,int r,int sc,int sw){
        return sw>0 ? s.kit().fill(c, Math.min(r,10), sc) : s.kit().fill(c, Math.min(r,10));
    }
    static int shade(int c, float f){
        int a=(c>>>24)&0xFF, r=(c>>16)&0xFF, gC=(c>>8)&0xFF, b=c&0xFF;
        r=Math.min(255,Math.round(r*f)); gC=Math.min(255,Math.round(gC*f)); b=Math.min(255,Math.round(b*f));
        return (a<<24)|(r<<16)|(gC<<8)|b;
    }
    void addSecHdr(LinearLayout root, String text, int color){
        TextView t=s.kit().heading(text.replaceAll("^[^\\p{L}\\p{N}]+",""));
        t.setPadding(0,s.kit().dp(18),0,s.kit().dp(6));
        root.addView(t);
    }
    // small low-emphasis action chip (e.g. the "clear" links under scan results):
    // a real bordered button with a comfortable tap target instead of bare text
    TextView miniChip(String text, View.OnClickListener l){
        TextView c=new TextView(s); c.setText(text);
        c.setTextColor(ASH); c.setTextSize(10); c.setGravity(Gravity.CENTER);
        c.setBackground(box(CARD,5,EDGE,1)); c.setPadding(26,8,26,8);
        LinearLayout.LayoutParams cl=new LinearLayout.LayoutParams(-2,-2); cl.setMargins(2,2,0,10);
        c.setLayoutParams(cl);
        c.setOnClickListener(l); pressFeedback(c);
        return c;
    }
    // concise "editorial data not loaded yet" notice card. Used when a set switch
    // removed unverified meta tables (Set 19 builds / augment tiers / roles) so
    // the UI degrades honestly instead of showing stale advice.
    void notice(LinearLayout root, String title, String body){
        LinearLayout card=new LinearLayout(s); card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(0xFF1A1400,8,GOLD,2)); card.setPadding(14,12,14,12);
        LinearLayout.LayoutParams cl=new LinearLayout.LayoutParams(-1,-2); cl.setMargins(0,4,0,10); card.setLayoutParams(cl);
        TextView t=new TextView(s); t.setText(title);
        t.setTextColor(GOLD); t.setTextSize(13); t.setTypeface(null,android.graphics.Typeface.BOLD);
        card.addView(t);
        if(body!=null && !body.isEmpty()){
            TextView b=new TextView(s); b.setText(body);
            b.setTextColor(ASH); b.setTextSize(11); b.setLineSpacing(3,1f); b.setPadding(0,6,0,0);
            card.addView(b);
        }
        root.addView(card);
    }
    // brief press-down feedback for panel buttons/tabs, without consuming the click
    void pressFeedback(final View v){
        v.setOnTouchListener(new View.OnTouchListener(){
            public boolean onTouch(View view, MotionEvent e){
                int a = e.getAction();
                if(a==MotionEvent.ACTION_DOWN){
                    view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start();
                } else if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_CANCEL){
                    view.animate().scaleX(1f).scaleY(1f).setDuration(110)
                        .setInterpolator(new android.view.animation.OvershootInterpolator()).start();
                }
                return false;
            }
        });
    }
    // Rows of equal-width option buttons used throughout SETUP. The selected
    // button is highlighted (BLOOD/BLOODL); others are idle (CARD/EDGE).
    interface PickSetter { void pick(int v); }
    void pickRow(LinearLayout root, String[] labels, int[] vals, int cur, int btmDp, PickSetter cb){
        LinearLayout row=new LinearLayout(s); row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2); rlp.setMargins(0,0,0,btmDp); row.setLayoutParams(rlp);
        for(int i=0;i<labels.length;i++){
            final int v=vals[i]; boolean sel=(cur==v);
            TextView btn=new TextView(s); btn.setText(labels[i]);
            btn.setTextColor(BONE); btn.setTextSize(12); btn.setGravity(Gravity.CENTER); btn.setPadding(0,10,0,10);
            btn.setBackground(box(sel?BLOOD:CARD,6,sel?BLOODL:EDGE,sel?2:1));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins(i>0?4:0,0,0,0); btn.setLayoutParams(lp);
            btn.setOnClickListener(new View.OnClickListener(){ public void onClick(View vw){ cb.pick(v); }});
            pressFeedback(btn); row.addView(btn);
        }
        root.addView(row);
    }
}
