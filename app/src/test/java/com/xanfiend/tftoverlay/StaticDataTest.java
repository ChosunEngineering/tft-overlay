package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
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

    // ---- Set 19 editorial guards: unverified meta tables must stay empty ----
    @Test public void augmentTiersAreGuardedEmptyForSet19(){
        assertFalse("Set 19 has no verified S/A/B/C tier list yet", AugmentData.hasTiers());
        assertEquals("no stale Set 18 augment ratings", 0, AugmentData.AUGMENTS.length);
        assertEquals("no stale comp priorities", 0, AugmentData.COMP_PRIORITIES.length);
        assertEquals("no stale exclusions", 0, AugmentData.EXCLUSIONS.length);
        assertEquals("no stale mechanics text", 0, AugmentData.MECHANICS.length);
        assertEquals("no stale fallback advice", "", AugmentData.FALLBACK);
        assertEquals("Set 19", AugmentData.SET_LABEL);
        // generic invariant for whenever rated entries are added back
        for(AugmentData.AugmentEntry a : AugmentData.AUGMENTS){
            assertFalse("augment name must be set", a.name.trim().isEmpty());
            assertTrue("tier '"+a.tier+"' for "+a.name+" must be S/A/B/C",
                Arrays.asList("S","A","B","C").contains(a.tier));
            assertNotNull("comps must be non-null (may be empty)", a.comps);
        }
    }

    @Test public void traitTableIsThe50VerifiedSet19Traits(){
        assertEquals("CommunityDragon sets[\"19\"].traits = 50", 50, TraitData.TRAITS.length);
        Set<String> names = new HashSet<>();
        for(String[] row : TraitData.TRAITS){
            assertEquals("each trait row is {name, breakpoints, effect}", 3, row.length);
            assertFalse("trait name must be set", row[0].trim().isEmpty());
            assertTrue("duplicate trait "+row[0], names.add(row[0]));
            assertFalse("breakpoints must be set", row[1].trim().isEmpty());
            assertFalse("effect must be set", row[2].trim().isEmpty());
            // CDragon placeholder / markup must have been normalized away
            assertFalse("unresolved placeholder in "+row[0]+": "+row[2], row[2].contains("@"));
            assertFalse("raw html tag in "+row[0]+": "+row[2], row[2].contains("<"));
            assertFalse("raw html tag in "+row[0]+": "+row[2], row[2].contains(">"));
            // breakpoints are either "N / N / ..." or the dash for Mystical Instrument
            if(!row[1].equals("\u2014")){
                for(String part : row[1].split("/")){
                    String p = part.trim();
                    assertFalse("non-numeric breakpoint in "+row[0]+": "+row[1], p.isEmpty());
                    Integer.parseInt(p); // must parse
                }
            }
        }
        for(String must : new String[]{"Arcanist","Renegade","Hitmaker","Bodyguard","Frontman",
                "Choreographer","Rock","EDM","Encore","Juggernaut","Hyperpop","Heartsteel",
                "Gu Feng","Illbeats","Ionic Spark","K/DA","Manager","Slayer","Beach Pop",
                "Pentakill","Prodigy","Swiftstriker","Trickshot","True Damage","Classical",
                "Jazz","Tango","Synthwave","Emo","Disco","Melodic Heart","Beat Master","R&B",
                "Goth","Record Mogul","Country","Hype Man","Indie","Rising Star","Superstar",
                "Composer","Producer","Collab","Windblessed","8-Bit","Mariachi",
                "One Monster Band","Freestyle","Mystical Instrument","Boy Band"}){
            assertTrue("missing Set 19 trait "+must, names.contains(must));
        }
    }

    @Test public void traitBreakpointsAreNormalized(){
        assertEquals("1 / 3 / 5 / 7", breakpointsOf("Heartsteel"));       // 7-7 + 7-25000 collapsed
        assertEquals("3 / 5 / 7", breakpointsOf("Pentakill"));            // duplicate 7 collapsed
        assertEquals("3 / 5", breakpointsOf("True Damage"));              // duplicated blocks collapsed
        assertEquals("3 / 5 / 7 / 10 / 13 / 15 / 21", breakpointsOf("K/DA"));
        assertEquals("3 / 5 / 7 / 10", breakpointsOf("Ionic Spark"));
        assertEquals("3 / 4 / 5 / 7", breakpointsOf("Rock"));
        assertEquals("2 / 4 / 6", breakpointsOf("Arcanist"));
        assertEquals("1 / 2", breakpointsOf("R&B"));
        assertEquals("\u2014", breakpointsOf("Mystical Instrument"));     // not a champion trait
        assertEquals("1", breakpointsOf("Freestyle"));
    }

    private static String breakpointsOf(String trait){
        for(String[] row : TraitData.TRAITS) if(row[0].equals(trait)) return row[1];
        return null;
    }

    // ---- Korean aliases: verified against live CDragon ko_kr.json (Set 19) ----
    @Test public void everyTraitHasVerifiedKoreanAlias(){
        for(String[] row : TraitData.TRAITS){
            String ko = TraitData.koName(row[0]);
            assertNotNull("missing Korean alias for "+row[0], ko);
            assertFalse("blank Korean alias for "+row[0], ko.trim().isEmpty());
        }
        assertEquals(50, TraitData.KO_NAMES.size());
        assertEquals("비전 마법사", TraitData.koName("Arcanist"));
        assertEquals("전쟁기계", TraitData.koName("Juggernaut"));
        assertEquals("학살자", TraitData.koName("Slayer"));
        assertEquals("경호대", TraitData.koName("Bodyguard"));
        assertEquals("락", TraitData.koName("Rock"));
        assertEquals("고풍", TraitData.koName("Gu Feng"));
        assertEquals("하이퍼팝", TraitData.koName("Hyperpop"));
        assertEquals("바람의 축복", TraitData.koName("Windblessed"));
        assertEquals("원 몬스터 밴드", TraitData.koName("One Monster Band"));
        assertEquals("K/DA", TraitData.koName("K/DA"));
        assertEquals("True Damage", TraitData.koName("True Damage"));
        assertNull(TraitData.koName("NotATrait"));
        assertNull(TraitData.koName(null));
    }
}
