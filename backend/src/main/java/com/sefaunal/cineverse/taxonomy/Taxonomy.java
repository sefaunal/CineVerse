package com.sefaunal.cineverse.taxonomy;

public enum Taxonomy {

    GENRE("genres", "genreIds", "error.genre.notFound", "error.genre.inUse"),
    LANGUAGE("languages", "languageIds", "error.language.notFound", "error.language.inUse");

    final String collection;
    /** The movie field that holds the ids of these terms. */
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
