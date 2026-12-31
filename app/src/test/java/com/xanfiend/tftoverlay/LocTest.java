package com.xanfiend.tftoverlay;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.*;

/** Runtime UI localizer: Korean devices get Korean, everyone else keeps English. */
public class LocTest {

    @Test public void koreanDeviceGetsKorean() {
        Locale prev = Locale.getDefault();
        try {
            Locale.setDefault(Locale.KOREAN);
            assertTrue(Loc.ko());
            assertEquals("풀", Loc.t("POOL", "풀"));
            assertEquals("증강", Loc.t("AUGMENTS", "증강"));
        } finally {
            Locale.setDefault(prev);
        }
    }

    @Test public void koreanRegionLocaleAlsoGetsKorean() {
        Locale prev = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ko-KR"));
            assertTrue(Loc.ko());
            assertEquals("골드", Loc.t("GOLD", "골드"));
        } finally {
            Locale.setDefault(prev);
        }
    }

    @Test public void englishDeviceKeepsEnglish() {
        Locale prev = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);
            assertFalse(Loc.ko());
            assertEquals("POOL", Loc.t("POOL", "풀"));
            assertEquals("GOLD", Loc.t("GOLD", "골드"));
        } finally {
            Locale.setDefault(prev);
        }
    }
}
