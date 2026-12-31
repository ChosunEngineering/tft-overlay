package com.xanfiend.tftoverlay;

import java.util.Locale;

/**
 * Tiny runtime UI localizer for the Korean fork.
 *
 * The whole UI is built programmatically in Java (no XML layouts), so every
 * user-facing label calls {@code Loc.t(english, korean)}: Korean devices see
 * Korean, every other locale keeps the original English string. Keeping English
 * as the fallback means the upstream English behaviour and all pure-logic unit
 * tests stay unchanged. String resources that Android itself renders (the app
 * label and the accessibility service description) live in res/values-ko/.
 */
final class Loc {

    private Loc() {}

    /** True when the device language is Korean (ko, ko-KR, ...). */
    static boolean ko() {
        try {
            String lang = Locale.getDefault().getLanguage();
            return "ko".equalsIgnoreCase(lang);
        } catch (Exception e) {
            return false;
        }
    }

    /** Pick the Korean string on Korean devices, otherwise the English one. */
    static String t(String en, String ko) {
        return ko() ? ko : en;
    }
}
