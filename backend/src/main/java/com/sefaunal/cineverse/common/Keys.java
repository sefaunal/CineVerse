package com.sefaunal.cineverse.common;

import java.text.Normalizer;
import java.util.Locale;

/** Keys for comparing text. Uniqueness and search share them, so both treat the same names as equal. */
public final class Keys {

    private Keys() {
    }

    /**
     * For names of movies, actors, genres and languages. The four Turkish and English forms of the letter i (I, i,
     * dotless U+0131, dotted capital U+0130) count as one: no single locale lower-cases Turkish names correctly
     * without breaking English ones.
     */
    public static String ofName(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC)
                .replaceAll("[\\s\\p{Z}\\p{Cntrl}]+", " ")
                .strip()
                .replaceAll("[I\\u0131\\u0130]|i\\u0307", "i")
                .toLowerCase(Locale.ROOT);
    }

    /** For user names and email addresses. */
    public static String ofAccount(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
