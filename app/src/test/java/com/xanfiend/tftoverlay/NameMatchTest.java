package com.xanfiend.tftoverlay;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;

/* Pure JVM tests for the fuzzy champion-name matcher. */
public class NameMatchTest {

    private static final List<String> ROSTER = Arrays.asList(
        "Jhin", "Vex", "Corki", "Samira", "Kai'Sa", "Bel'Veth", "AurelionSol", "TwistedFate");

    // ---- norm ----
    @Test public void normStripsToAz() {
        assertEquals("kaisa", NameMatch.norm("Kai'Sa"));
        assertEquals("belveth", NameMatch.norm("Bel'Veth"));
        assertEquals("twistedfate", NameMatch.norm("TwistedFate"));
        assertEquals("", NameMatch.norm(null));
        assertEquals("aurelionsol", NameMatch.norm("Aurelion Sol 2"));
    }

    // ---- norm: Hangul survives (Korean client roster) ----
    @Test public void normPreservesHangul() {
        assertEquals("아칼리", NameMatch.norm("아칼리"));
        assertEquals("렉사이", NameMatch.norm("렉'사이"));
        assertEquals("카이사", NameMatch.norm("카이사 2"));      // digits still stripped
        assertEquals("kaisa", NameMatch.norm("Kai'Sa"));       // Latin unchanged
    }

    // ---- bestMatch: Korean names match after normalization ----
    @Test public void koreanNamesMatch() {
        List<String> ko = Arrays.asList("아칼리", "렉사이", "코부코");
        assertEquals("아칼리", NameMatch.bestMatch("아칼리", ko));
        assertEquals("렉사이", NameMatch.bestMatch("렉 사이", ko));   // space-insensitive
    }

    // ---- 1-2 syllable Hangul: exact match only (no fuzzy hallucinations) ----
    @Test public void shortHangulNamesMatchExactOnly() {
        List<String> ko = Arrays.asList("애니", "조이", "케인", "진", "쉔", "아칼리");
        assertEquals("애니", NameMatch.bestMatch("애니", ko));
        assertEquals("조이", NameMatch.bestMatch("조이", ko));
        assertEquals("케인", NameMatch.bestMatch("케인", ko));
        assertEquals("진", NameMatch.bestMatch("진", ko));       // 1-syllable exact
        assertEquals("쉔", NameMatch.bestMatch("쉔", ko));       // 1-syllable exact
        assertEquals("조이", NameMatch.bestMatch("조 이", ko));  // norm strips the space
        // one-syllable slip on a 2-syllable name must NOT resolve
        assertNull(NameMatch.bestMatch("에니", ko));
        assertNull(NameMatch.bestMatch("조잉", ko));
        assertNull(NameMatch.bestMatch("케닌", ko));
        assertNull(NameMatch.bestMatch("아칼", ko));            // 2-char truncation of 아칼리
        assertNull(NameMatch.bestMatch("지", ko));             // unknown 1-syllable
    }

    @Test public void longerHangulNamesStillAllowScaledTolerance() {
        List<String> ko = Arrays.asList("아펠리오스", "트리스타나");
        assertEquals("아펠리오스", NameMatch.bestMatch("아펠리오스", ko));
        assertEquals("아펠리오스", NameMatch.bestMatch("아펠리오샤", ko)); // len5 tol1
        assertEquals("트리스타나", NameMatch.bestMatch("트리스타나", ko));
        assertNull(NameMatch.bestMatch("아펠리우샤", ko));        // 2 edits > tol(5)=1
        assertNull(NameMatch.bestMatch("아펠리", ko));           // 3/5 < 80% and 2 edits
    }

    // ---- matchHangulAlias helper (ScreenScanner trait/augment/champ aliases) ----
    @Test public void hangulAliasMatching() {
        // 1-2 syllable: exact only
        assertTrue(NameMatch.matchHangulAlias(NameMatch.norm("조이"), NameMatch.norm("조이")));
        assertTrue(NameMatch.matchHangulAlias(NameMatch.norm("진"), NameMatch.norm("진")));
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("조잉"), NameMatch.norm("조이")));
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("진수"), NameMatch.norm("진")));
        // 3-4 syllables: exact or OCR block wraps the name (extra digits/space)
        assertTrue(NameMatch.matchHangulAlias(NameMatch.norm("사냥꾼"), NameMatch.norm("사냥꾼")));
        assertTrue(NameMatch.matchHangulAlias(NameMatch.norm("사냥꾼 2"), NameMatch.norm("사냥꾼")));
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("사냥"), NameMatch.norm("사냥꾼")));
        // 5+ syllables: one edit tolerated
        assertTrue(NameMatch.matchHangulAlias(NameMatch.norm("아펠리오샤"), NameMatch.norm("아펠리오스")));
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("아펠리우샤"), NameMatch.norm("아펠리오스")));
        // Latin text never matches a Hangul alias
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("ahri"), NameMatch.norm("아리")));
        assertFalse(NameMatch.matchHangulAlias(NameMatch.norm("아리"), null));
    }

    // ---- editDistance ----
    @Test public void editDistanceBasics() {
        assertEquals(0, NameMatch.editDistance("jhin", "jhin"));
        assertEquals(1, NameMatch.editDistance("jhin", "jhln"));
        assertEquals(1, NameMatch.editDistance("samira", "samlra"));
        assertEquals(4, NameMatch.editDistance("", "vex".concat("x")));
    }

    // ---- tolerance ----
    @Test public void toleranceScalesWithLength() {
        assertEquals(0, NameMatch.tolerance(4));   // short = exact only
        assertEquals(1, NameMatch.tolerance(5));
        assertEquals(1, NameMatch.tolerance(7));
        assertEquals(2, NameMatch.tolerance(8));
        assertEquals(2, NameMatch.tolerance(11));
    }

    // ---- bestMatch: exact ----
    @Test public void exactMatches() {
        assertEquals("Jhin", NameMatch.bestMatch("Jhin", ROSTER));
        assertEquals("Vex", NameMatch.bestMatch("vex", ROSTER));
        assertEquals("Kai'Sa", NameMatch.bestMatch("KaiSa", ROSTER));   // apostrophe-insensitive
    }

    // ---- bestMatch: tolerates OCR slips on longer names ----
    @Test public void recoversSingleOcrError() {
        assertEquals("Corki", NameMatch.bestMatch("Corkl", ROSTER));        // i->l, len5 tol1
        assertEquals("Samira", NameMatch.bestMatch("Samlra", ROSTER));      // i->l, len6 tol1
        assertEquals("AurelionSol", NameMatch.bestMatch("AurelionSel", ROSTER)); // o->e, len11 tol2
    }

    // ---- bestMatch: short names stay exact-only ----
    @Test public void shortNamesNoFuzzy() {
        assertNull(NameMatch.bestMatch("Jhln", ROSTER));   // 4-char target, no fuzzy
        assertNull(NameMatch.bestMatch("Vox", ROSTER));    // would be Vex but exact-only
    }

    // ---- bestMatch: containment path (OCR ⊆ target or target ⊆ OCR, >=80% overlap) ----
    @Test public void containmentTargetContainsOcr() {
        // "twistedfat" is 10/11 chars of "TwistedFate" -> containment fires, d=1
        assertEquals("TwistedFate", NameMatch.bestMatch("TwistedFat",
                Arrays.asList("TwistedFate", "Samira")));
    }
    @Test public void containmentOcrContainsTarget() {
        // OCR has trailing junk: "SamiraQ" contains "samira" at 6/7 > 80%
        assertEquals("Samira", NameMatch.bestMatch("SamiraQ",
                Arrays.asList("Corki", "Samira")));
    }
    @Test public void containmentTooShortForEightyPctRule() {
        // "Twisted" (7) vs "TwistedFate" (11): 7/11 < 80% -> containment not triggered;
        // edit distance = 4, tolerance(11) = 2 -> no match
        assertNull(NameMatch.bestMatch("Twisted", Arrays.asList("TwistedFate")));
    }

    // ---- bestMatch: rejects junk and ambiguity ----
    @Test public void rejectsJunk() {
        assertNull(NameMatch.bestMatch("zzzzz", ROSTER));
        assertNull(NameMatch.bestMatch("ab", ROSTER));     // too short
    }
    @Test public void rejectsAmbiguousTie() {
        // both candidates are edit-distance 1 from "aaaaa" -> ambiguous -> null
        assertNull(NameMatch.bestMatch("aaaaa", Arrays.asList("aaaab", "aaaac")));
    }
}
