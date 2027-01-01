package com.sefaunal.cineverse.common;

import java.util.Arrays;
import java.util.Optional;

/** Unique indexes on the {@link Keys} fields and the messages shown when they are violated. */
public enum UniqueField {

    MOVIE_TITLE("movies", "title", "error.movie.duplicate"),
    ACTOR_NAME("actors", "name", "error.actor.duplicate"),
    GENRE_NAME("genres", "name", "error.genre.duplicate"),
    LANGUAGE_NAME("languages", "name", "error.language.duplicate"),
    USER_USERNAME("users", "username", "error.username.taken"),
    USER_EMAIL("users", "email", "error.email.taken");

    private final String collection;
    private final String field;
    private final Message message;

    UniqueField(String collection, String field, String message) {
        this.collection = collection;
        this.field = field;
        this.message = new Message(message);
    }

    public String collection() {
        return collection;
    }

    public String field() {
        return field;
    }

    public String keyField() {
        return field + "Key";
    }

    public Message message() {
        return message;
    }

    public String indexName() {
        return "uq_" + collection + "_" + field;
    }

    /** MongoDB names the violated index only in the error text. */
    public static Optional<UniqueField> violatedBy(String errorMessage) {
        return Arrays.stream(values())
                .filter(unique -> errorMessage != null && errorMessage.contains(unique.indexName()))
                .findFirst();
    }
}
