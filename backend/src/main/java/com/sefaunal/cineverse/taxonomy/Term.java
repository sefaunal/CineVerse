package com.sefaunal.cineverse.taxonomy;

import com.sefaunal.cineverse.common.Keys;
import org.springframework.data.annotation.Id;

/** Tür ya da dil. İkisi aynı yapıdadır, ayrı koleksiyonlarda durur. */
public record Term(@Id String id, String name, String nameKey) {

    static Term named(String name) {
        return new Term(null, name, Keys.ofName(name));
    }
}
