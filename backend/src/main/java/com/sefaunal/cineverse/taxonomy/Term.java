package com.sefaunal.cineverse.taxonomy;

import com.sefaunal.cineverse.common.Keys;
import org.springframework.data.annotation.Id;

/** A genre or a language. Both have the same shape and live in separate collections. */
public record Term(@Id String id, String name, String nameKey) {

    static Term named(String name) {
        return new Term(null, name, Keys.ofName(name));
    }
}
