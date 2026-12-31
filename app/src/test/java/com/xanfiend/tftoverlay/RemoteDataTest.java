package com.xanfiend.tftoverlay;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/**
 * RemoteData.validate() is the guard that prevents a truncated or garbled
 * network fetch from overwriting the bundled set data.
 * Robolectric runner for real org.json; validate() itself has no Android calls.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class RemoteDataTest {

    // ---- helpers ----

    /** Build a minimal valid payload: setName + 6-element champs (tier 0 empty,
     *  tiers 1-5 each with one champ) + 6-element size. */
    private static JSONObject valid() throws Exception {
        JSONObject o = new JSONObject();
        o.put("setName", "Set 17");
        JSONArray champs = new JSONArray();
        champs.put(new JSONArray());                     // tier 0: empty placeholder
        for (int t = 1; t <= 5; t++) {
            JSONArray tier = new JSONArray();
            tier.put("Champ" + t);
            champs.put(tier);
        }
        o.put("champs", champs);
        JSONArray size = new JSONArray();
        for (int i = 0; i < 6; i++) size.put(t1SizeFor(i));
        o.put("size", size);
        return o;
    }

    private static int t1SizeFor(int i) { return i == 0 ? 0 : (30 - i * 3); }

    // ---- valid case ----

    @Test public void validPayloadPasses() throws Exception {
        assertTrue(RemoteData.validate(valid()));
    }

    @Test public void tier0EmptyIsOk() throws Exception {
        // index 0 is explicitly NOT required to be non-empty
        JSONObject o = valid();
        assertTrue(RemoteData.validate(o)); // already has empty tier 0 — just confirm
    }

    // ---- required field missing ----

    @Test public void missingSetNameFails() throws Exception {
        JSONObject o = valid();
        o.remove("setName");
        assertFalse(RemoteData.validate(o));
    }

    @Test public void missingChampsFails() throws Exception {
        JSONObject o = valid();
        o.remove("champs");
        assertFalse(RemoteData.validate(o));
    }

    @Test public void missingSizeFails() throws Exception {
        JSONObject o = valid();
        o.remove("size");
        assertFalse(RemoteData.validate(o));
    }

    // ---- wrong array lengths ----

    @Test public void champsShortFails() throws Exception {
        JSONObject o = valid();
        // replace champs with only 5 entries
        JSONArray short5 = new JSONArray();
        for (int t = 1; t <= 5; t++) { JSONArray tier = new JSONArray(); tier.put("C"+t); short5.put(tier); }
        o.put("champs", short5);
        assertFalse(RemoteData.validate(o));
    }

    @Test public void sizeLongFails() throws Exception {
        JSONObject o = valid();
        JSONArray size7 = new JSONArray();
        for (int i = 0; i < 7; i++) size7.put(10);
        o.put("size", size7);
        assertFalse(RemoteData.validate(o));
    }

    // ---- 7-cost sets: 8-element champs/size (empty tier 6, 7-costs at index 7) ----

    private static JSONObject withSevenCost() throws Exception {
        JSONObject o = valid();
        o.getJSONArray("champs").put(new JSONArray());                       // tier 6: none
        JSONArray seven = new JSONArray(); seven.put("Sona"); seven.put("Rakan");
        o.getJSONArray("champs").put(seven);                                 // tier 7
        JSONArray size = o.getJSONArray("size"); size.put(0); size.put(6);
        return o;
    }

    @Test public void sevenCostPayloadPasses() throws Exception {
        assertTrue(RemoteData.validate(withSevenCost()));
    }

    @Test public void sevenCostSizeMustMatchChamps() throws Exception {
        JSONObject o = withSevenCost();
        o.put("size", valid().getJSONArray("size"));    // 6 sizes vs 8 tiers
        assertFalse(RemoteData.validate(o));
    }

    @Test public void nineTiersFails() throws Exception {
        JSONObject o = withSevenCost();
        o.getJSONArray("champs").put(new JSONArray());
        o.getJSONArray("size").put(0);
        assertFalse(RemoteData.validate(o));
    }

    @Test public void sevenCostRosterShapePasses() throws Exception {
        assertTrue(RemoteData.validRosterShape(withSevenCost()));
    }

    @Test public void zeroPoolSizeFails() throws Exception {
        JSONObject o = valid();
        o.getJSONArray("size").put(3, 0);
        assertFalse(RemoteData.validate(o));
    }

    @Test public void nonNumericPoolSizeFailsAtSyncTime() throws Exception {
        org.json.JSONObject o = new org.json.JSONObject(
            "{\"setName\":\"S\",\"champs\":[[],[\"A\"],[\"B\"],[\"C\"],[\"D\"],[\"E\"]],"
            + "\"size\":[0,30,25,\"x\",10,9]}");
        assertFalse(RemoteData.validate(o));
    }

    @Test public void positiveRequiresEveryTierOneToFive(){
        assertTrue(RemoteData.positive(new int[]{0, 30, 25, 18, 10, 9}));
        assertFalse(RemoteData.positive(new int[]{0, 30, 0, 18, 10, 9}));
        assertFalse(RemoteData.positive(new int[]{0, 30, 25}));
    }

    // ---- empty tier 1-5 ----

    @Test public void emptyTierOneFails() throws Exception {
        JSONObject o = valid();
        JSONArray champs = o.getJSONArray("champs");
        champs.put(1, new JSONArray()); // replace tier 1 with empty array
        assertFalse(RemoteData.validate(o));
    }

    @Test public void emptyTierFiveFails() throws Exception {
        JSONObject o = valid();
        JSONArray champs = o.getJSONArray("champs");
        champs.put(5, new JSONArray());
        assertFalse(RemoteData.validate(o));
    }

    @Test public void nullTierTwoFails() throws Exception {
        // optJSONArray returns null when slot holds a non-array value
        JSONObject o = valid();
        JSONArray champs = o.getJSONArray("champs");
        champs.put(2, "not-an-array");
        assertFalse(RemoteData.validate(o));
    }

    // ---- extra fields are tolerated ----

    @Test public void extraFieldsIgnored() throws Exception {
        JSONObject o = valid();
        o.put("gods", new JSONArray());
        o.put("patch", "15.10");
        o.put("version", 42);
        assertTrue(RemoteData.validate(o));
    }

    // ---- apply(): a bad event block must not cost the valid main set ----

    private static JSONObject eventBlock(int tiers, int sizeLen) throws Exception {
        JSONObject ev = new JSONObject();
        ev.put("name", "TestEvent");
        JSONArray champs = new JSONArray();
        champs.put(new JSONArray());
        for (int t = 1; t < tiers; t++) champs.put(new JSONArray().put("Ev" + t));
        ev.put("champs", champs);
        if (sizeLen > 0) {
            JSONArray size = new JSONArray();
            for (int i = 0; i < sizeLen; i++) size.put(i == 0 ? 0 : 10);
            ev.put("size", size);
        }
        return ev;
    }

    private static void applyKeepingSetData(JSONObject o, Runnable check) throws Exception {
        String name = SetData.SET_NAME; int[] size = SetData.SIZE; String[][] champs = SetData.CHAMPS;
        String[][] ko = SetData.KO_CHAMPS;
        boolean[][] unlock = SetData.UNLOCKABLE;
        try {
            assertTrue(RemoteData.apply(o));
            check.run();
        } finally {
            SetData.SET_NAME = name; SetData.SIZE = size; SetData.CHAMPS = champs;
            SetData.KO_CHAMPS = ko; SetData.UNLOCKABLE = unlock;
            SetData.EVENT_NAME = null; SetData.EVENT_SIZE = null;
            SetData.EVENT_CHAMPS = null; SetData.EVENT_GODS = null; SetData.EVENT_KO_CHAMPS = null;
            SetData.EVENT_UNLOCKABLE = null;
        }
    }

    private static JSONObject koreanTable(JSONObject o, String prefix) throws Exception {
        JSONArray champs = o.getJSONArray("champs");
        JSONArray ko = new JSONArray();
        for (int t = 0; t < champs.length(); t++) {
            JSONArray row = new JSONArray();
            JSONArray crow = champs.getJSONArray(t);
            for (int i = 0; i < crow.length(); i++) row.put(prefix + t + "_" + i);
            ko.put(row);
        }
        o.put("koChamps", ko);
        return o;
    }

    // ---- optional koChamps table ----

    @Test public void koChampsLoadsAndResolvesCanonicalEnglish() throws Exception {
        JSONObject o = koreanTable(valid(), "한");
        assertTrue(RemoteData.validate(o));
        applyKeepingSetData(o, () -> {
            assertNotNull(SetData.KO_CHAMPS);
            assertEquals("한1_0", SetData.KO_CHAMPS[1][0]);
            assertEquals("Champ1", SetData.canonicalChamp("한1_0"));   // Korean -> English key
            assertEquals("Champ1", SetData.canonicalChamp("Champ1"));
            assertNull(SetData.canonicalChamp("없는챔프"));
        });
    }

    @Test public void missingKoChampsIsValidAndClearsMismatchedTable() throws Exception {
        JSONObject o = valid();   // no koChamps, 5 champs — cannot use a 65-name table
        assertTrue(RemoteData.validate(o));
        applyKeepingSetData(o, () -> {
            assertEquals("Set 17", SetData.SET_NAME);
            assertNull("shape-mismatched Korean table must be cleared", SetData.KO_CHAMPS);
        });
    }

    @Test public void missingKoChampsKeepsPreviousTableWhenShapeMatches() throws Exception {
        String name = SetData.SET_NAME; int[] size = SetData.SIZE; String[][] champs = SetData.CHAMPS;
        String[][] ko = SetData.KO_CHAMPS;
        boolean[][] unlock = SetData.UNLOCKABLE;
        try {
            // Build a full-roster payload with koChamps, apply it, then re-send the
            // same roster without koChamps: the loaded table must survive.
            JSONObject withKo = valid();
            JSONArray champsArr = new JSONArray();
            champsArr.put(new JSONArray());
            for (int t = 1; t <= 5; t++) {
                JSONArray row = new JSONArray();
                for (String c : SetData.CHAMPS[t]) row.put(c);
                champsArr.put(row);
            }
            withKo.put("champs", champsArr);
            koreanTable(withKo, "한");
            assertTrue(RemoteData.validate(withKo));
            assertTrue(RemoteData.apply(withKo));
            String[][] loaded = SetData.KO_CHAMPS;
            assertNotNull(loaded);

            JSONObject noKo = valid();
            noKo.put("champs", new JSONArray(champsArr.toString()));
            assertTrue(RemoteData.validate(noKo));
            assertTrue(RemoteData.apply(noKo));
            assertSame(loaded, SetData.KO_CHAMPS);
        } finally {
            SetData.SET_NAME = name; SetData.SIZE = size; SetData.CHAMPS = champs;
            SetData.KO_CHAMPS = ko; SetData.UNLOCKABLE = unlock;
            SetData.EVENT_CHAMPS = null; SetData.EVENT_KO_CHAMPS = null;
            SetData.EVENT_UNLOCKABLE = null;
        }
    }

    @Test public void malformedKoChampsIsIgnoredNotFatal() throws Exception {
        JSONObject o = valid();          // 6 rows
        JSONArray ko = new JSONArray();  // only 2 rows — malformed
        ko.put(new JSONArray());
        ko.put(new JSONArray().put("한"));
        o.put("koChamps", ko);
        assertTrue(RemoteData.validate(o));
        applyKeepingSetData(o, () -> {
            assertEquals("Set 17", SetData.SET_NAME);
            assertEquals("Champ1", SetData.canonicalChamp("Champ1"));
            assertNull(SetData.KO_CHAMPS);
        });

        // non-string / blank entries inside a shape-matching table are rejected too
        JSONObject o2 = koreanTable(valid(), "한");
        o2.getJSONArray("koChamps").getJSONArray(1).put(0, JSONObject.NULL);
        applyKeepingSetData(o2, () -> assertNull(SetData.KO_CHAMPS));
    }

    @Test public void badEventTierStillAppliesMainSet() throws Exception {
        JSONObject o = valid();
        JSONObject ev = eventBlock(8, 8);
        ev.getJSONArray("champs").put(6, JSONObject.NULL);   // tier 6 is not an array
        o.put("event", ev);
        applyKeepingSetData(o, () -> {
            assertEquals("Set 17", SetData.SET_NAME);
            assertNull(SetData.EVENT_CHAMPS);
        });
    }

    @Test public void eventWithSizeRowShorterThanTiersIsDropped() throws Exception {
        JSONObject o = valid();
        o.put("event", eventBlock(8, 0));   // 8 tiers, no size row, main size has 6
        applyKeepingSetData(o, () -> {
            assertEquals("Set 17", SetData.SET_NAME);
            assertNull(SetData.EVENT_CHAMPS);
        });
    }

    @Test public void goodEventIsKept() throws Exception {
        JSONObject o = valid();
        o.put("event", eventBlock(6, 6).put("size", new JSONArray().put(0).put(30).put(25).put(18).put(10).put(9)));
        applyKeepingSetData(o, () -> {
            assertNotNull(SetData.EVENT_CHAMPS);
            assertEquals("TestEvent", SetData.EVENT_NAME);
        });
    }
    // ---- Set 19: 7-cost bag rule + optional unlockable table ----

    @Test public void sevenCostTierNeedsPositiveBagSize() throws Exception {
        JSONObject o = withSevenCost();
        o.getJSONArray("size").put(7, 0);      // non-empty tier 7 with zero bag
        assertFalse(RemoteData.validate(o));
        assertFalse(RemoteData.extraTiersHaveBags(new int[]{0,30,25,18,10,9,0,0},
                o.getJSONArray("champs")));
    }

    @Test public void emptySixCostRowWithZeroSizeIsFine() throws Exception {
        JSONObject o = withSevenCost();
        assertTrue(RemoteData.extraTiersHaveBags(new int[]{0,30,25,18,10,9,0,9},
                o.getJSONArray("champs")));
        assertTrue(RemoteData.validate(o));
    }

    /** A Set 19-shaped payload: 8 rows (empty 6), 7-cost tier, parallel koChamps + unlockable. */
    private static JSONObject set19Like() throws Exception {
        JSONObject o = new JSONObject();
        o.put("setName", "Set 19 - Prismatic Tour");
        o.put("patch", "19.2");
        JSONArray champs = new JSONArray();
        champs.put(new JSONArray());                          // 0
        champs.put(new JSONArray().put("Elise"));             // 1
        champs.put(new JSONArray().put("Ashe"));              // 2
        champs.put(new JSONArray().put("Tibbers"));           // 3
        champs.put(new JSONArray().put("Jinx"));              // 4
        champs.put(new JSONArray().put("Akali (K/DA)").put("Akali (True Damage)")); // 5
        champs.put(new JSONArray());                          // 6: no 6-cost
        champs.put(new JSONArray().put("BaronNashor").put("Sona")); // 7
        o.put("champs", champs);
        JSONArray sz = new JSONArray();
        sz.put(0); sz.put(30); sz.put(25); sz.put(18); sz.put(10); sz.put(9); sz.put(0); sz.put(9);
        o.put("size", sz);
        JSONArray ko = new JSONArray();
        ko.put(new JSONArray());
        ko.put(new JSONArray().put("엘리스"));
        ko.put(new JSONArray().put("애쉬"));
        ko.put(new JSONArray().put("티버"));
        ko.put(new JSONArray().put("징크스"));
        ko.put(new JSONArray().put("아칼리").put("아칼리"));
        ko.put(new JSONArray());
        ko.put(new JSONArray().put("내셔남작").put("소나"));
        o.put("koChamps", ko);
        JSONArray u = new JSONArray();
        u.put(new JSONArray());
        u.put(new JSONArray().put(false));
        u.put(new JSONArray().put(true));
        u.put(new JSONArray().put(true));
        u.put(new JSONArray().put(true));
        u.put(new JSONArray().put(true).put(true));
        u.put(new JSONArray());
        u.put(new JSONArray().put(true).put(true));
        o.put("unlockable", u);
        return o;
    }

    @Test public void set19ShapedPayloadAppliesRosterKoAndUnlockables() throws Exception {
        JSONObject o = set19Like();
        assertTrue(RemoteData.validate(o));
        applyKeepingSetData(o, () -> {
            assertEquals("Set 19 - Prismatic Tour", SetData.SET_NAME);
            assertEquals(8, SetData.CHAMPS.length);
            assertEquals(0, SetData.CHAMPS[6].length);
            assertEquals(2, SetData.CHAMPS[7].length);
            assertEquals("BaronNashor", SetData.CHAMPS[7][0]);
            assertEquals(9, SetData.SIZE[7]);
            assertEquals("아칼리", SetData.KO_CHAMPS[5][1]);
            assertEquals("Akali (True Damage)", SetData.canonicalChamp("Akali (True Damage)"));
            assertTrue(SetData.isUnlockable("Ashe"));
            assertTrue(SetData.isUnlockable("BaronNashor"));
            assertTrue(SetData.isUnlockable("Akali (K/DA)"));
            assertTrue(SetData.isUnlockable("Jinx"));
            assertFalse(SetData.isUnlockable("Elise"));
        });
    }

    @Test public void malformedUnlockableIsIgnoredNotFatal() throws Exception {
        JSONObject o = set19Like();
        // 0/1 is not a JSON boolean -> table ignored, main set still applies
        o.getJSONArray("unlockable").getJSONArray(1).put(0, 1);
        assertTrue(RemoteData.validate(o));
        applyKeepingSetData(o, () -> {
            assertEquals("Set 19 - Prismatic Tour", SetData.SET_NAME);
            assertNull("malformed unlockable must be dropped", SetData.UNLOCKABLE);
            assertEquals("Sona", SetData.canonicalChamp("Sona"));
        });

        // shape mismatch (short row) is ignored too
        JSONObject o2 = set19Like();
        o2.getJSONArray("unlockable").getJSONArray(7).put(new JSONArray().put(true));
        applyKeepingSetData(o2, () -> {
            assertEquals("Set 19 - Prismatic Tour", SetData.SET_NAME);
            assertNull(SetData.UNLOCKABLE);
        });

        // absent unlockable on a different roster clears the old table
        JSONObject o3 = valid();
        applyKeepingSetData(o3, () -> assertNull(SetData.UNLOCKABLE));
    }

    @Test public void missingUnlockableKeepsPreviousTableWhenRosterMatches() throws Exception {
        String name = SetData.SET_NAME; int[] size = SetData.SIZE; String[][] champs = SetData.CHAMPS;
        String[][] ko = SetData.KO_CHAMPS; boolean[][] unlock = SetData.UNLOCKABLE;
        try {
            JSONObject withU = set19Like();
            assertTrue(RemoteData.apply(withU));
            boolean[][] loaded = SetData.UNLOCKABLE;
            assertNotNull(loaded);
            JSONObject noU = set19Like();
            noU.remove("unlockable");
            assertTrue(RemoteData.apply(noU));
            assertSame("same roster keeps the loaded unlockable table", loaded, SetData.UNLOCKABLE);
        } finally {
            SetData.SET_NAME = name; SetData.SIZE = size; SetData.CHAMPS = champs;
            SetData.KO_CHAMPS = ko; SetData.UNLOCKABLE = unlock;
            SetData.EVENT_CHAMPS = null; SetData.EVENT_KO_CHAMPS = null; SetData.EVENT_UNLOCKABLE = null;
        }
    }
}
