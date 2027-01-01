package com.sefaunal.cineverse.media;

/** Afişten türeyen sayfa renkleri, {@code #rrggbb}. ink/bg ve accentInk/accent karşıtlığı en az 4.5:1. */
public record Theme(String bg, String ink, String accent, String accentInk) {

    /** Siyah-beyaz afişler için. */
    public static final Theme NEUTRAL = new Theme("#1f2126", "#f4f1ea", "#e9b44c", "#231a06");
}
