package com.sefaunal.cineverse.media;

/** Page colours derived from a poster, for the light and the dark appearance. */
public record Theme(Palette light, Palette dark) {

    /** For black and white posters. */
    static final Theme NEUTRAL = new Theme(
            new Palette("#d8d2c8", "#1d1b1e", "#8c2a1c", "#fff1ec"),
            new Palette("#1f2126", "#f4f1ea", "#e9b44c", "#231a06"));
}
