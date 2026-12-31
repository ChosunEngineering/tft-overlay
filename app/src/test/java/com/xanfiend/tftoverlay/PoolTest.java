package com.xanfiend.tftoverlay;

import androidx.test.core.app.ApplicationProvider;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Pool's SharedPreferences-backed state, run under Robolectric so the real
 * Android framework SharedPreferences works on the JVM (no device needed).
 * Each test gets a fresh app context, so prefs start empty.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PoolTest {

    private Pool pool;

    @Before public void setUp(){
        pool = new Pool(ApplicationProvider.getApplicationContext());
    }

    @Test public void econStatePersistsAndGoldClampsAtZero(){
        // clamp check first, then set the value we expect to persist
        pool.setGold(-5); assertEquals("gold never goes negative", 0, pool.getGold());
        pool.setGold(42); assertEquals(42, pool.getGold());
        pool.setStreak(-3); assertEquals(-3, pool.getStreak());
        pool.setLevel(7);  assertEquals(7, pool.getLevel());
        pool.setStageRound("3-2"); assertEquals("3-2", pool.getStageRound());
        // a fresh Pool over the same context sees the persisted values
        Pool reopened = new Pool(ApplicationProvider.getApplicationContext());
        assertEquals(42, reopened.getGold());
        assertEquals(7, reopened.getLevel());
        assertEquals("3-2", reopened.getStageRound());
    }

    @Test public void privacyFlagDefaultsFalseThenSticks(){
        assertFalse(pool.getPrivacySeen());
        pool.setPrivacySeen(true);
        assertTrue(pool.getPrivacySeen());
    }

    @Test public void resetClearsEcon(){
        pool.setGold(50);
        pool.setStreak(4);
        pool.setStageRound("4-2");

        pool.reset();

        assertEquals("gold cleared", 0, pool.getGold());
        assertEquals("streak cleared", 0, pool.getStreak());
        assertEquals("stageRound cleared", "", pool.getStageRound());
    }

    @Test public void resetPreservesLevelAndPrivacyFlag(){
        pool.setLevel(6);
        pool.setPrivacySeen(true);

        pool.reset();

        assertEquals("level survives reset", 6, pool.getLevel());
        assertTrue("privacy flag survives reset", pool.getPrivacySeen());
    }

    @Test public void addAndSeenCountAndIsEmpty(){
        assertTrue(pool.isEmpty());
        pool.add("Jinx", 1);
        assertFalse(pool.isEmpty());
        assertEquals(1, pool.seenCount("Jinx"));
        pool.add("Jinx", 2);
        assertEquals(3, pool.seenCount("Jinx"));
        // subtract back to zero removes the entry
        pool.add("Jinx", -3);
        assertEquals(0, pool.seenCount("Jinx"));
        assertTrue(pool.isEmpty());
    }

    @Test public void addNeverGoesNegative(){
        pool.add("Corki", 1);
        pool.add("Corki", -99);
        assertEquals(0, pool.seenCount("Corki"));
    }

    @Test public void recentListCapsAtSix(){
        // Pool.RECENT_MAX = 6: only the 6 most-recently-touched champs are kept
        String[] champs = {"A","B","C","D","E","F","G"};
        for (String c : champs) pool.add(c, 1);
        List<String> recent = pool.recentList();
        assertEquals("capped at 6", 6, recent.size());
        assertEquals("most recent first", "G", recent.get(0));
        assertFalse("oldest evicted", recent.contains("A"));
    }

    @Test public void addOppCapsAtSeven(){
        for (int i = 0; i < 10; i++) pool.addOpp("Jinx", 1);
        assertEquals("opp count capped at 7", 7, pool.oppCount("Jinx"));
    }

    @Test public void settingsDefaultsAndRoundTrip(){
        // defaults match the documented values
        assertEquals("panel timeout default 30s", 30, pool.getPanelTimeout());
        assertEquals("rows fit the screen by default", 0, pool.getListRows());
        assertEquals("normal list size by default", 100, pool.getListScalePct());
        assertEquals("normal window width by default", 100, pool.getPanelSizePct());

        // each persists across a fresh Pool over the same context
        pool.setPanelTimeout(15);
        pool.setListRows(5);
        pool.setListScalePct(115);
        pool.setPanelSizePct(130);
        Pool re = new Pool(ApplicationProvider.getApplicationContext());
        assertEquals(15, re.getPanelTimeout());
        assertEquals(5, re.getListRows());
        assertEquals(115, re.getListScalePct());
        assertEquals(130, re.getPanelSizePct());
    }

    @Test public void panelTimeoutOffIsZero(){
        // "off" maps to 0 — the dismiss scheduler treats 0 as never-close
        pool.setPanelTimeout(0);
        assertEquals(0, pool.getPanelTimeout());
    }

    @Test public void automationPrefsDefaultsAndRoundTrip(){
        assertTrue("smart landing on by default", pool.getSmartLanding());

        pool.setSmartLanding(false);
        Pool re = new Pool(ApplicationProvider.getApplicationContext());
        assertFalse(re.getSmartLanding());
    }

    /** Reading the game and tapping for the player stay unreachable: Riot forbids both. */
    @Test public void liveToolsStayOff(){
        assertFalse(OverlayService.LIVE_TOOLS);
    }

    @Test public void resettingTheListPositionForgetsOnlyThatPosition(){
        pool.setHudPos("list_x", 40); pool.setHudPos("hud_gx", 7);
        pool.clearHudPos("list_x");
        assertEquals("back to the default", -1, pool.getHudPos("list_x", -1));
        assertEquals("others stay", 7, pool.getHudPos("hud_gx", -1));
    }

    @Test public void set19SevenCostTracksWithBagNineAndUnlockFlag(){
        assertEquals(7, Pool.costOf("Sona"));
        assertEquals(7, Pool.costOf("BaronNashor"));
        assertEquals(9, pool.remaining("Sona"));
        pool.add("Sona", 2);
        assertEquals(7, pool.remaining("Sona"));
        assertTrue(Pool.isUnlockable("Sona"));
        assertTrue(Pool.isUnlockable("BaronNashor"));
        assertFalse(Pool.isUnlockable("Elise"));
        // junk/thinning counters accept the 7-cost tier without crashing
        pool.setJunk(7, 2);
        assertEquals(2, pool.getJunk(7));
        pool.resetPool();
        assertEquals(9, pool.remaining("Sona"));
    }

    @Test public void bothAkaliVariantsTrackSeparately(){
        assertEquals(5, Pool.costOf("Akali (K/DA)"));
        assertEquals(5, Pool.costOf("Akali (True Damage)"));
        assertEquals(9, pool.remaining("Akali (K/DA)"));
        assertEquals(9, pool.remaining("Akali (True Damage)"));
        pool.add("Akali (True Damage)", 1);
        assertEquals("one variant's copies must not drain the other", 9, pool.remaining("Akali (K/DA)"));
        assertEquals(8, pool.remaining("Akali (True Damage)"));
        assertTrue(Pool.isUnlockable("Akali (K/DA)"));
        assertTrue(Pool.isUnlockable("Akali (True Damage)"));
    }
}
