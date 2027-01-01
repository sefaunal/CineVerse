package com.sefaunal.cineverse.common;

public final class Texts {

    private Texts() {
    }

    public static String strip(String value) {
        return value == null ? null : value.strip();
    }

    public static String stripToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
