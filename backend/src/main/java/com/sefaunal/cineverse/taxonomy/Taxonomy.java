package com.sefaunal.cineverse.taxonomy;

public enum Taxonomy {

    GENRE("genres", "genreIds", "Tür bulunamadı.", "Bu tür en az bir filmde kullanılıyor, silinemez."),
    LANGUAGE("languages", "languageIds", "Dil bulunamadı.", "Bu dil en az bir filmde kullanılıyor, silinemez.");

    final String collection;
    /** Filmlerde bu terimlerin kimliklerini tutan alan. */
    final String movieField;
    final String notFound;
    final String inUse;

    Taxonomy(String collection, String movieField, String notFound, String inUse) {
        this.collection = collection;
        this.movieField = movieField;
        this.notFound = notFound;
        this.inUse = inUse;
    }
}
