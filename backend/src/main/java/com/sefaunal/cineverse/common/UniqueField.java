package com.sefaunal.cineverse.common;

import java.util.Arrays;
import java.util.Optional;

/** {@link Keys} anahtarları üzerindeki benzersiz indeksler ve ihlal edildiklerinde gösterilecek mesajlar. */
public enum UniqueField {

    MOVIE_TITLE("movies", "title", "Bu adda bir film zaten var."),
    ACTOR_NAME("actors", "name", "Bu adda bir oyuncu zaten var."),
    GENRE_NAME("genres", "name", "Bu adda bir tür zaten var."),
    LANGUAGE_NAME("languages", "name", "Bu adda bir dil zaten var."),
    USER_USERNAME("users", "username", "Bu kullanıcı adı alınmış."),
    USER_EMAIL("users", "email", "Bu e-posta adresi kullanılıyor.");

    private final String collection;
    private final String field;
    private final String message;

    UniqueField(String collection, String field, String message) {
        this.collection = collection;
        this.field = field;
        this.message = message;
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

    public String message() {
        return message;
    }

    public String indexName() {
        return "uq_" + collection + "_" + field;
    }

    /** MongoDB ihlal edilen indeksi yalnızca hata metninde bildirir. */
    public static Optional<UniqueField> violatedBy(String errorMessage) {
        return Arrays.stream(values())
                .filter(unique -> errorMessage != null && errorMessage.contains(unique.indexName()))
                .findFirst();
    }
}
