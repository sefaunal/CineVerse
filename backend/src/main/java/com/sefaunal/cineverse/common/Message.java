package com.sefaunal.cineverse.common;

/** Key of a text in messages.properties, with the values for its placeholders. */
public record Message(String key, Object... arguments) {

    static final Message INVALID = new Message("error.invalid");
    static final Message INVALID_VALUE = new Message("error.value.invalid");
    static final Message REQUIRED = new Message("error.value.required");
}
