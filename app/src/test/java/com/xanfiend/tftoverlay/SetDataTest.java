package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import static org.junit.Assert.*;

/** Structural integrity of the set roster — guards manual + remote set updates. */
public class SetDataTest {

    @Test public void champsTableShape(){
        assertEquals("6 cost tiers incl. the unused index 0", 6, SetData.CHAMPS.length);
        assertEquals("tier 0 is the empty sentinel", 0, SetData.CHAMPS[0].length);
        for(int c = 1; c <= 5; c++)
            assertTrue("cost "+c+" tier must be non-empty", SetData.CHAMPS[c].length > 0);
    }

    @Test public void sizeTableMatchesTiers(){
        assertEquals(6, SetData.SIZE.length);
        assertEquals(0, SetData.SIZE[0]);
        for(int c = 1; c <= 5; c++)
            assertTrue("pool size for cost "+c+" must be positive", SetData.SIZE[c] > 0);
    }

    @Test public void oddsCoverEveryLevelAndCost(){
        // RollMath / odds tab index ODDS[level][cost-1] up to level 10, cost 5
        assertTrue("need rows up to level 10", SetData.ODDS.length >= 11);
        for(int lvl = 1; lvl < SetData.ODDS.length; lvl++){
            assertEquals("level "+lvl+" must list 5 cost columns", 5, SetData.ODDS[lvl].length);
            for(int i = 0; i < 5; i++){
                int pct = SetData.ODDS[lvl][i];
                assertTrue("odds % out of range at lvl "+lvl, pct >= 0 && pct <= 100);
            }
        }
    }

    @Test public void godsArrayNeverNull(){
        // sets without a Realm of Gods ship an empty list, never null
        assertNotNull(SetData.GODS);
    }

    @Test public void noChampionAppearsInTwoTiers(){
        List<String> all = new ArrayList<>();
        for(int c = 1; c <= 5; c++) for(String n : SetData.CHAMPS[c]) all.add(n);
        assertEquals("a champion must appear in exactly one cost tier",
            all.size(), new HashSet<>(all).size());
    }

    private static int indexOf(int tier, String name){
        for(int i = 0; i < SetData.CHAMPS[tier].length; i++)
            if(SetData.CHAMPS[tier][i].equals(name)) return i;
        return -1;
    }

    @Test public void koreanRosterParallelsChamps(){
        assertNotNull("bundled Korean fallback table", SetData.KO_CHAMPS);
        assertEquals(SetData.CHAMPS.length, SetData.KO_CHAMPS.length);
        for(int c = 0; c < SetData.CHAMPS.length; c++){
            assertEquals("cost "+c+" Korean row length", SetData.CHAMPS[c].length, SetData.KO_CHAMPS[c].length);
            for(String k : SetData.KO_CHAMPS[c]) assertFalse("Korean name must be non-empty", k.trim().isEmpty());
        }
        // Korean names matched to the English table through CDragon apiName
        assertEquals("아칼리", SetData.KO_CHAMPS[1][indexOf(1, "Akali")]);
        assertEquals("렉사이", SetData.KO_CHAMPS[1][indexOf(1, "RekSai")]);
        assertEquals("쉔", SetData.KO_CHAMPS[2][indexOf(2, "Shen")]);
        assertEquals("카시오페아", SetData.KO_CHAMPS[3][indexOf(3, "Cassiopeia")]);
        assertEquals("아펠리오스", SetData.KO_CHAMPS[4][indexOf(4, "Aphelios")]);
    }

    @Test public void canonicalChampResolvesEnglishAndKorean(){
        assertEquals("Akali", SetData.canonicalChamp("Akali"));
        assertEquals("Akali", SetData.canonicalChamp("아칼리"));
        assertEquals("RekSai", SetData.canonicalChamp("렉'사이"));
        assertEquals("Shen", SetData.canonicalChamp("쉔"));
        assertEquals("Vi", SetData.canonicalChamp("바이"));
        assertNull(SetData.canonicalChamp("존재하지않는챔프"));
        assertNull(SetData.canonicalChamp(""));
        assertNull(SetData.canonicalChamp(null));
    }
}
