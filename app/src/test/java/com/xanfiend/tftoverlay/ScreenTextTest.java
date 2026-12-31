package com.xanfiend.tftoverlay;

import java.util.Locale;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/** What the player reads: Korean names and texts, line breaks, and where the list sits. */
public class ScreenTextTest {
    private Locale before;
    @Before public void korean(){ before=Locale.getDefault(); Locale.setDefault(Locale.KOREAN); }
    @After public void restore(){ Locale.setDefault(before); }

    @Test public void everyChampionHasItsOwnKoreanName(){
        java.util.Set<String> seen=new java.util.HashSet<>();
        for(String[] tier : SetData.CHAMPS) for(String n : tier){
            String l=SetData.label(n);
            assertTrue(n+" has no Korean name: "+l, l.matches(".*[가-힣].*"));
            assertTrue("two champions are both called "+l, seen.add(l));
        }
    }

    @Test public void namesAreSpacedTheWayTheGameWritesThem(){
        assertEquals("리 신", SetData.label("LeeSin"));
        assertEquals("미스 포츈", SetData.label("MissFortune"));
        assertEquals("카이사", SetData.label("KaiSa"));
    }

    @Test public void koreanGuideMatchesTheEnglishOne(){
        int phases=OpenerData.phases().length, slams=OpenerData.slams().length,
            principles=OpenerData.principles().length, positions=OpenerData.positions().length;
        Locale.setDefault(Locale.ENGLISH);
        assertEquals(OpenerData.phases().length, phases);
        assertEquals(OpenerData.slams().length, slams);
        assertEquals(OpenerData.principles().length, principles);
        assertEquals(OpenerData.positions().length, positions);
    }

    @Test public void koreanWordsStayWholeAtALineBreak(){
        String s="목록을 띄우는 데 필요해요 (3개)";
        String kept=Kit.keepWords(s);
        assertEquals("only invisible marks are added", s, kept.replace("\u2060",""));
        assertFalse("a break is still possible at every space", kept.contains("\u2060 ") || kept.contains(" \u2060"));
        assertTrue(kept.startsWith("목\u2060록\u2060을 "));
        assertEquals("English is left alone", "Tap to open", Kit.keepWords("Tap to open"));
    }

    @Test public void theListStartsOnTheScreenAndBelowTheShop(){
        int[][] screens={{2340,1080},{2400,1080},{2800,1752},{2560,1600},{2960,1848},{2208,1768},{1080,2340}};
        for(int[] d : screens){
            int w=d[0], h=d[1], list=Math.min(w,h)*3/10, gap=16;
            int x=ListSpot.x(w,h,list,gap), y=ListSpot.y(w,h);
            assertTrue(w+"x"+h, x>=gap && x+list<=w);
            if(w>h) assertTrue(w+"x"+h+" covers the shop", y>=Math.round(h*ListSpot.SHOP_BOTTOM));
            assertTrue(ListSpot.rows(h,y,h/9,h/6,gap)>=3);
        }
    }
}
