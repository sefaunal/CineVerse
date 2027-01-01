package com.sefaunal.cineverse.media;

enum ImageFormat {

    JPEG("jpg"), PNG("png");

    private final String extension;

    ImageFormat(String extension) {
        this.extension = extension;
    }

    String extension() {
        return extension;
    }
}
