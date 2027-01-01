package com.sefaunal.cineverse.movie;

import com.sefaunal.cineverse.common.ApiException;
import org.springframework.data.domain.Sort;

enum MovieSort {

    NEWEST(Sort.by(Sort.Direction.DESC, "createdAt", "id")),
    RELEASE(Sort.by(Sort.Direction.DESC, "releaseDate", "id")),
    RATING(Sort.by(Sort.Direction.DESC, "rating", "id")),
    TITLE(Sort.by("title", "id"));

    final Sort order;

    MovieSort(Sort order) {
        this.order = order;
    }

    static MovieSort of(String value) {
        return switch (value) {
            case "newest" -> NEWEST;
            case "release" -> RELEASE;
            case "rating" -> RATING;
            case "title" -> TITLE;
            default -> throw ApiException.invalid("sort", "Sıralama newest, release, rating ya da title olmalı.");
        };
    }
}
