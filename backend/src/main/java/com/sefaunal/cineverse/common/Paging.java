package com.sefaunal.cineverse.common;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

public record Paging(int page, int size) {

    public Paging {
        if (page < 0) {
            throw ApiException.invalid("page", "error.page.invalid");
        }
        if (size < 1 || size > 100) {
            throw ApiException.invalid("size", "error.size.invalid");
        }
    }

    public <T> PageResponse<T> find(MongoTemplate mongo, Query query, Class<T> type) {
        long total = mongo.count(query, type);
        long offset = (long) page * size;
        // The driver takes the offset as an int; a huge page number must not overflow back to the first page.
        List<T> items = offset >= total ? List.of() : mongo.find(Query.of(query).skip(offset).limit(size), type);
        return PageResponse.of(items, this, total);
    }
}
