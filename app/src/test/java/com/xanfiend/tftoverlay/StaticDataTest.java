package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

/** Well-formedness of the static reference tables (OPENER / AUGMENTS / TRAITS). */
public class StaticDataTest {

    @Test public void openerTablesAreWellFormed(){
        assertTrue(OpenerData.PHASES.length > 0);
        for(String[] row : OpenerData.PHASES) assertTrue(row.length > 0);
        assertTrue(OpenerData.SLAMS.length > 0);
        for(String[] row : OpenerData.SLAMS) assertTrue(row.length > 0);
        assertTrue(OpenerData.PRINCIPLES.length > 0);
        for(String p : OpenerData.PRINCIPLES) assertFalse(p.trim().isEmpty());
    }

    @Test public void augmentsHaveNameAndValidTier(){
        assertTrue(AugmentData.AUGMENTS.length > 0);
        for(AugmentData.AugmentEntry a : AugmentData.AUGMENTS){
            assertFalse("augment name must be set", a.name.trim().isEmpty());
            assertTrue("tier '"+a.tier+"' for "+a.name+" must be S/A/B/C",
                Arrays.asList("S","A","B","C").contains(a.tier));
            assertNotNull("comps must be non-null (may be empty)", a.comps);
        }
    }

    @Test public void traitRowsHaveNameBreakpointEffect(){
        assertTrue(TraitData.TRAITS.length > 0);
        for(String[] row : TraitData.TRAITS){
            assertEquals("each trait row is {name, breakpoints, effect}", 3, row.length);
            assertFalse("trait name must be set", row[0].trim().isEmpty());
            assertFalse("breakpoints must be set", row[1].trim().isEmpty());
        }
    }

    // ---- Korean aliases: verified against live CDragon ko_kr.json (Set 18) ----
    @Test public void everyTraitHasVerifiedKoreanAlias(){
        for(String[] row : TraitData.TRAITS){
            String ko = TraitData.koName(row[0]);
            assertNotNull("missing Korean alias for "+row[0], ko);
            assertFalse("blank Korean alias for "+row[0], ko.trim().isEmpty());
        }
        assertEquals("사냥꾼", TraitData.koName("Hunter"));
        assertEquals("거석", TraitData.koName("Monolith"));
        assertEquals("최상위 포식자", TraitData.koName("Apex Predator"));
        assertEquals("약탈자", TraitData.koName("Ravager"));
        assertNull(TraitData.koName("NotATrait"));
        assertNull(TraitData.koName(null));
    }

    @Test public void augmentKoreanAliasesAreVerifiedAndUnmappedStayNull(){
        java.util.Map<String,String> byName = new java.util.HashMap<>();
        for(AugmentData.AugmentEntry a : AugmentData.AUGMENTS) byName.put(a.name, a.ko);
        assertEquals("남작의 소굴", byName.get("Baron's Lair"));
        assertEquals("부스터 팩+", byName.get("Booster Pack+"));
        assertEquals("판도라의 아이템 III", byName.get("Pandora's Items 3"));
        assertEquals("검 제작자", byName.get("Swordsmith"));
        assertEquals("내면의 야수", byName.get("Beast Within"));
        assertEquals("해와 달", byName.get("Sun and Moon"));
        assertEquals("작은 털뭉치 친구", byName.get("Small Furry Friend"));
        assertNull("no CDragon Set 18 match -> no fabricated alias", byName.get("Component Grab Bag"));
        assertNull("not in CDragon Set 18 augments", byName.get("Meditation"));
        int aliased = 0;
        for(AugmentData.AugmentEntry a : AugmentData.AUGMENTS){
            if(a.ko != null){ assertFalse(a.ko.trim().isEmpty()); aliased++; }
        }
        assertEquals(28, aliased);
    }
}
