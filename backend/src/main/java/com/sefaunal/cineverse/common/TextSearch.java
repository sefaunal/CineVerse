package com.sefaunal.cineverse.common;

import java.util.regex.Pattern;

public final class TextSearch {

    private static final int MAX_LENGTH = 200;

    private TextSearch() {
    }

    /** {@link Keys#ofName} ile üretilmiş alanlarda metni düz metin olarak arar. Boş aramada null döner. */
    public static Pattern containing(String query) {
        String key = query == null ? "" : Keys.ofName(query);
        if (key.isEmpty()) {
            return null;
        }
        if (key.length() > MAX_LENGTH) {
            throw ApiException.invalid("q", "Arama metni en çok " + MAX_LENGTH + " karakter olabilir.");
        }
        return Pattern.compile(Pattern.quote(key));
    }
}
