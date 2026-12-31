package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import static org.junit.Assert.*;

/** Structural integrity of the Set 19 roster — guards manual + remote set updates. */
public class SetDataTest {

    @Test public void champsTableShape(){
        assertEquals("8 cost rows: index 0 + 1..5 + empty 6 + 7-cost tier", 8, SetData.CHAMPS.length);
        assertEquals("tier 0 is the empty sentinel", 0, SetData.CHAMPS[0].length);
        for(int c = 1; c <= 5; c++)
            assertTrue("cost "+c+" tier must be non-empty", SetData.CHAMPS[c].length > 0);
        assertEquals("Set 19 has no 6-cost tier", 0, SetData.CHAMPS[6].length);
        assertEquals("Set 19 has four 7-cost units", 4, SetData.CHAMPS[7].length);
        int total = 0;
        for(int c = 1; c < SetData.CHAMPS.length; c++) total += SetData.CHAMPS[c].length;
        assertEquals("Set 19 has 94 champions", 94, total);
    }

    @Test public void set19TierCounts(){
        assertEquals(15, SetData.CHAMPS[1].length);
        assertEquals(18, SetData.CHAMPS[2].length);
        assertEquals(16, SetData.CHAMPS[3].length);
        assertEquals(22, SetData.CHAMPS[4].length);
        assertEquals(19, SetData.CHAMPS[5].length);
        assertEquals(4,  SetData.CHAMPS[7].length);
    }

    @Test public void setNameIsSet19(){
        assertTrue(SetData.SET_NAME.startsWith("Set 19"));
        assertEquals("19.2", SetData.PATCH);
    }

    @Test public void sizeTableMatchesTiers(){
        assertEquals(8, SetData.SIZE.length);
        assertEquals(0, SetData.SIZE[0]);
        assertArrayEquals("Set 19 bags: 30/25/18/10/9 + no 6-cost + 9 for 7-cost",
                new int[]{0, 30, 25, 18, 10, 9, 0, 9}, SetData.SIZE);
        for(int c = 1; c <= 5; c++)
            assertTrue("pool size for cost "+c+" must be positive", SetData.SIZE[c] > 0);
        assertEquals("7-cost bag size is 9 (Legendary pool)", 9, SetData.SIZE[7]);
    }

    @Test public void sevenCostBucket(){
        assertArrayEquals(new String[]{"BaronNashor","Rakan","Smeech","Sona"}, SetData.CHAMPS[7]);
        assertEquals("7-cost cart has 9 copies", 9, SetData.SIZE[7]);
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
        // spot-check Set 19 odds (MetaTFT 19.2) at the classic breakpoints
        assertArrayEquals(new int[]{55,30,15,0,0}, SetData.ODDS[4]);
        assertArrayEquals(new int[]{16,30,43,10,1}, SetData.ODDS[7]);
        assertArrayEquals(new int[]{15,20,32,30,3}, SetData.ODDS[8]);
        assertArrayEquals(new int[]{5,10,20,40,25}, SetData.ODDS[10]);
    }

    @Test public void xpToNextIsSet19Verified(){
        // Riot 19.1: 7->8 = 60; MetaTFT/TFTAcademy/TFTFlow: 60/68/68 for 8/9/10
        assertArrayEquals(new int[]{0, 2, 2, 6, 10, 20, 36, 60, 68, 68, 0}, SetData.XP_TO_NEXT);
        assertEquals(60, Pool.xpToNext(7));
        assertEquals(68, Pool.xpToNext(8));
        assertEquals(68, Pool.xpToNext(9));
        assertEquals(0, Pool.xpToNext(10));
    }

    @Test public void godsArrayNeverNull(){
        // sets without a Realm of Gods ship an empty list, never null
        assertNotNull(SetData.GODS);
        assertEquals(0, SetData.GODS.length);
    }

    @Test public void noChampionAppearsInTwoTiers(){
        List<String> all = new ArrayList<>();
        for(int c = 1; c < SetData.CHAMPS.length; c++) for(String n : SetData.CHAMPS[c]) all.add(n);
        assertEquals("a champion must appear in exactly one cost tier",
            all.size(), new HashSet<>(all).size());
        assertEquals(94, all.size());
    }

    @Test public void bothAkaliVariantsAreDistinctRosterUnits(){
        List<String> five = Arrays.asList(SetData.CHAMPS[5]);
        assertTrue("Akali (K/DA) must be on the 5-cost roster", five.contains("Akali (K/DA)"));
        assertTrue("Akali (True Damage) must be on the 5-cost roster", five.contains("Akali (True Damage)"));
        assertNotEquals("Akali (K/DA)", "Akali (True Damage)");
        assertNotEquals("distinct canonical keys",
                ChampionTemplates.templateKey("Akali (K/DA)"),
                ChampionTemplates.templateKey("Akali (True Damage)"));
        // the duplicate-name collapse must not have dropped one (94 total, not 93)
        assertEquals(94, countRoster());
    }

    private static int countRoster(){
        int n = 0;
        for(int c = 1; c < SetData.CHAMPS.length; c++) n += SetData.CHAMPS[c].length;
        return n;
    }

    private static int indexOf(int tier, String name){
        for(int i = 0; i < SetData.CHAMPS[tier].length; i++)
            if(SetData.CHAMPS[tier][i].equals(name)) return i;
        return -1;
    }

    @Test public void koreanRosterParallelsChamps(){
        assertNotNull("bundled Korean fallback table", SetData.KO_CHAMPS);
        assertEquals(SetData.CHAMPS.length, SetData.KO_CHAMPS.length);
        int total = 0;
        for(int c = 0; c < SetData.CHAMPS.length; c++){
            assertEquals("cost "+c+" Korean row length", SetData.CHAMPS[c].length, SetData.KO_CHAMPS[c].length);
            for(String k : SetData.KO_CHAMPS[c]) assertFalse("Korean name must be non-empty", k.trim().isEmpty());
            total += SetData.KO_CHAMPS[c].length;
        }
        assertEquals("94 Korean names", 94, total);
        // Korean names matched to the English table through CDragon apiName
        assertEquals("엘리스", SetData.KO_CHAMPS[1][indexOf(1, "Elise")]);
        assertEquals("카이사", SetData.KO_CHAMPS[3][indexOf(3, "KaiSa")]);
        assertEquals("크산테", SetData.KO_CHAMPS[3][indexOf(3, "KSante")]);
        assertEquals("아리", SetData.KO_CHAMPS[4][indexOf(4, "Ahri")]);
        assertEquals("아펠리오스", SetData.KO_CHAMPS[5][indexOf(5, "Aphelios")]);
        assertEquals("내셔남작", SetData.KO_CHAMPS[7][indexOf(7, "BaronNashor")]);
        // CDragon ko_kr names BOTH Akalis "아칼리"
        assertEquals("아칼리", SetData.KO_CHAMPS[5][indexOf(5, "Akali (K/DA)")]);
        assertEquals("아칼리", SetData.KO_CHAMPS[5][indexOf(5, "Akali (True Damage)")]);
    }

    @Test public void canonicalChampResolvesEnglishAndKorean(){
        assertEquals("Akali (K/DA)", SetData.canonicalChamp("Akali (K/DA)"));
        assertEquals("Akali (True Damage)", SetData.canonicalChamp("Akali (True Damage)"));
        // bare Akali alias resolves to the first variant; popup traits correct it
        assertEquals("Akali (K/DA)", SetData.canonicalChamp("Akali"));
        assertEquals("Akali (K/DA)", SetData.canonicalChamp("아칼리"));
        assertEquals("Elise", SetData.canonicalChamp("Elise"));
        assertEquals("Elise", SetData.canonicalChamp("엘리스"));
        assertEquals("KaiSa", SetData.canonicalChamp("카이사"));
        assertEquals("BaronNashor", SetData.canonicalChamp("내셔남작"));
        assertEquals("KSante", SetData.canonicalChamp("크산테"));
        assertNull(SetData.canonicalChamp("존재하지않는챔프"));
        assertNull(SetData.canonicalChamp(""));
        assertNull(SetData.canonicalChamp(null));
    }

    @Test public void variantTraitsDisambiguateAkali(){
        assertEquals("K/DA", SetData.variantLabel("Akali (K/DA)"));
        assertEquals("True Damage", SetData.variantLabel("Akali (True Damage)"));
        assertEquals("", SetData.variantLabel("Ahri"));
        assertEquals("Akali", SetData.variantBase("Akali (K/DA)"));
        assertEquals("Akali", SetData.variantBase("Akali (True Damage)"));
        assertEquals("Ahri", SetData.variantBase("Ahri"));
        // popup traits pick the right Akali variant
        assertEquals("Akali (True Damage)",
                SetData.resolveVariantByTraits("Akali (K/DA)", Arrays.asList("True Damage", "Freestyle")));
        assertEquals("Akali (K/DA)",
                SetData.resolveVariantByTraits("Akali (K/DA)", Arrays.asList("K/DA")));
        // no matching trait info -> unchanged; ordinary champs untouched
        assertEquals("Akali (K/DA)", SetData.resolveVariantByTraits("Akali (K/DA)", Arrays.asList("Hyperpop")));
        assertEquals("Ahri", SetData.resolveVariantByTraits("Ahri", Arrays.asList("K/DA")));
    }

    @Test public void unlockableTableIsParallelAndVerified(){
        assertNotNull(SetData.UNLOCKABLE);
        assertEquals(SetData.CHAMPS.length, SetData.UNLOCKABLE.length);
        int total = 0, unlocked = 0;
        int[] perCost = new int[SetData.CHAMPS.length];
        for(int c = 0; c < SetData.CHAMPS.length; c++){
            assertEquals("unlockable row "+c+" length", SetData.CHAMPS[c].length, SetData.UNLOCKABLE[c].length);
            for(int i = 0; i < SetData.UNLOCKABLE[c].length; i++){
                total++;
                if(SetData.UNLOCKABLE[c][i]){ unlocked++; perCost[c]++; }
            }
        }
        assertEquals(94, total);
        assertEquals("verified Set 19 unlockables = 32", 32, unlocked);
        assertArrayEquals("1/5/2/9/11/0/4 by cost tier", new int[]{0,1,5,2,9,11,0,4}, perCost);
        assertTrue(SetData.isUnlockable("Kobuko"));
        assertTrue(SetData.isUnlockable("Ashe"));
        assertTrue(SetData.isUnlockable("Tibbers"));
        assertTrue(SetData.isUnlockable("Akali (K/DA)"));
        assertTrue(SetData.isUnlockable("Akali (True Damage)"));
        assertTrue(SetData.isUnlockable("Gwen"));
        assertTrue(SetData.isUnlockable("Sona"));
        assertTrue(SetData.isUnlockable("BaronNashor"));
        assertFalse(SetData.isUnlockable("Elise"));
        assertFalse(SetData.isUnlockable("Ahri"));
        assertFalse(SetData.isUnlockable("Vi"));
        assertFalse(SetData.isUnlockable("__nobody__"));
        assertFalse(SetData.isUnlockable(null));
    }
}
