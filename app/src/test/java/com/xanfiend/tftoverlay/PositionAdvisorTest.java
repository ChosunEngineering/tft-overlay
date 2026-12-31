package com.xanfiend.tftoverlay;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * PositionAdvisor is pure logic (ThreatData roles + CompAdvisor carry pick).
 * With the Set 19 guard (no verified role table yet) the placement map must be
 * skipped honestly instead of sorting every unit into the backline.
 */
public class PositionAdvisorTest {

    @Test public void emptyBoardHasBoardFalse() {
        PositionAdvisor.Plan p = PositionAdvisor.plan(Collections.<String>emptyList(), "3-2");
        assertFalse(p.hasBoard);
        assertTrue(p.tips.isEmpty());
        assertTrue(p.frontline.isEmpty());
        assertTrue(p.backline.isEmpty());
        assertTrue(p.flankers.isEmpty());
    }

    @Test public void nullBoardHasBoardFalse() {
        PositionAdvisor.Plan p = PositionAdvisor.plan(null, "2-1");
        assertFalse(p.hasBoard);
    }

    @Test public void set19BoardHasNoGuessedRoleLists(){
        List<String> board = Arrays.asList("Elise", "Leona", "Akali (K/DA)", "Sona");
        PositionAdvisor.Plan p = PositionAdvisor.plan(board, "3-1");
        assertTrue(p.hasBoard);
        assertFalse("roles are not loaded for Set 19", p.rolesKnown);
        assertTrue("no guessed frontline", p.frontline.isEmpty());
        assertTrue("no guessed backline", p.backline.isEmpty());
        assertTrue("no guessed flankers", p.flankers.isEmpty());
        assertEquals("no invented carry", "", p.carry);
    }

    @Test public void evenRoundCarryGoesBackLeft() {
        // "2-2" → round 2 (even) → BACK-LEFT
        PositionAdvisor.Plan p = PositionAdvisor.plan(Arrays.asList("Ahri"), "2-2");
        assertEquals("BACK-LEFT corner", p.carryCorner);
    }

    @Test public void oddRoundCarryGoesBackRight() {
        // "2-3" → round 3 (odd) → BACK-RIGHT
        PositionAdvisor.Plan p = PositionAdvisor.plan(Arrays.asList("Ahri"), "2-3");
        assertEquals("BACK-RIGHT corner", p.carryCorner);
    }

    @Test public void emptyStageRoundDefaultsToLeft() {
        // round = 0 (even) → BACK-LEFT
        PositionAdvisor.Plan p = PositionAdvisor.plan(Arrays.asList("Ahri"), "");
        assertEquals("BACK-LEFT corner", p.carryCorner);
    }

    @Test public void nullStageRoundDefaultsToLeft() {
        PositionAdvisor.Plan p = PositionAdvisor.plan(Arrays.asList("Ahri"), null);
        assertEquals("BACK-LEFT corner", p.carryCorner);
    }

    @Test public void tipsNonEmptyForAnyBoard() {
        PositionAdvisor.Plan p = PositionAdvisor.plan(Arrays.asList("Ahri", "Leona"), "3-1");
        assertFalse("at least the carry-corner tip should be present", p.tips.isEmpty());
    }

    @Test public void manyChampsOnBoardStaySafe(){
        List<String> board = Arrays.asList(SetData.CHAMPS[1][0], SetData.CHAMPS[5][0],
                SetData.CHAMPS[5][1], SetData.CHAMPS[7][0]);
        PositionAdvisor.Plan p = PositionAdvisor.plan(board, "4-1");
        assertTrue(p.hasBoard);
        assertFalse(p.rolesKnown);
        assertTrue(p.frontline.isEmpty() && p.backline.isEmpty() && p.flankers.isEmpty());
    }
}
