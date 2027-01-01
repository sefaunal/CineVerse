package com.sefaunal.cineverse.common;

import org.springframework.data.mongodb.core.query.Collation;

public final class TurkishOrder {

    /** Names sort by the Turkish alphabet: c with cedilla comes after c, not after z. English names keep their order. */
    public static final Collation COLLATION = Collation.of("tr");

    private TurkishOrder() {
    }
}
