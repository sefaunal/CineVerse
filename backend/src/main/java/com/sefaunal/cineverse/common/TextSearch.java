package com.sefaunal.cineverse.common;

import java.util.regex.Pattern;

public final class TextSearch {

    private static final int MAX_LENGTH = 200;

    private TextSearch() {
    }

    /** Finds the text literally in fields made with {@link Keys#ofName}. Returns null for an empty query. */
    public static Pattern containing(String query) {
        String key = query == null ? "" : Keys.ofName(query);
        if (key.isEmpty()) {
            return null;
        }
        if (key.length() > MAX_LENGTH) {
            throw ApiException.invalid("q", "error.search.tooLong", MAX_LENGTH);
        }
        return Pattern.compile(Pattern.quote(key));
    }
}
