package com.sefaunal.cineverse.media;

public final class ImageUrls {

    static final String PATH = "/media/images/";

    private ImageUrls() {
    }

    public static String of(String fileName) {
        return fileName == null ? null : PATH + fileName;
    }
}
