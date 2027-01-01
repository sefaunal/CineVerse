package com.sefaunal.cineverse.taxonomy;

public record TermResponse(String id, String name) {

    public static TermResponse of(Term term) {
        return new TermResponse(term.id(), term.name());
    }
}
