package com.sefaunal.cineverse.common;

import org.springframework.data.mongodb.core.query.Collation;

public final class TurkishOrder {

    /** Ada göre sıralamada Türkçe alfabe: ç, c'den sonra gelir, z'den sonra değil. */
    public static final Collation COLLATION = Collation.of("tr");

    private TurkishOrder() {
    }
}
