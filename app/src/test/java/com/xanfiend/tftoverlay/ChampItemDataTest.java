package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

/** Set 19 guard: the unverified Set 18 meta-build snapshot must stay cleared so
 *  the BUILDS tab / COACH degrade honestly instead of recommending stale items. */
public class ChampItemDataTest {

    @Test public void set19BuildsAreGuardedEmpty(){
        assertFalse("no verified Set 19 build table yet", ChampItemData.hasAny());
        assertTrue(ChampItemData.names().isEmpty());
        assertEquals("Set 19", ChampItemData.SET_LABEL);
        assertEquals("", ChampItemData.PATCH);
    }

    @Test public void noStaleSet18ChampionIsStillACarry(){
        for(String old : new String[]{"MasterYi","Pebbles","Aphelios","Sivir","Morgana","Teemo","Ahri"}){
            assertFalse(old+" must not carry a stale Set 18 build", ChampItemData.has(old));
            assertNull(ChampItemData.get(old));
            assertEquals("", ChampItemData.tierOf(old));
        }
        assertFalse(ChampItemData.has("__nobody__"));
        assertNull(ChampItemData.get("__nobody__"));
    }

    @Test public void wonkyEditorialFieldsNeverReturnJunk(){
        // the full Set 19 roster resolves to no build / no tier / no crash
        for(int c = 1; c < SetData.CHAMPS.length; c++){
            for(String champ : SetData.CHAMPS[c]){
                assertFalse(ChampItemData.has(champ));
                assertNull(ChampItemData.get(champ));
                assertEquals("", ChampItemData.tierOf(champ));
            }
        }
    }

    @Test public void recommendStillReadsBoardWithoutInventingACarry(){
        CompAdvisor.Rec r = CompAdvisor.recommend(Arrays.asList("Akali (K/DA)", "Ahri"));
        assertTrue(r.hasBoard);
        assertEquals("no carry guessed without verified builds", "", r.carry);
        assertEquals("", r.comp);
        assertEquals(0, r.items.length);
        assertTrue(r.alsoCarries.isEmpty());
    }

    @Test public void recommendOnEmptyBoardHasNothing(){
        CompAdvisor.Rec r = CompAdvisor.recommend(Collections.<String>emptyList());
        assertFalse(r.hasBoard);
        assertEquals("", r.carry);
    }

    @Test public void recommendWithNoCarriesStillReadsBoard(){
        CompAdvisor.Rec r = CompAdvisor.recommend(Arrays.asList("__filler__"));
        assertTrue(r.hasBoard);     // a board was scanned
        assertEquals("", r.carry);  // but no itemizable carry on it
    }
}
