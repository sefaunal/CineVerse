package com.sefaunal.cineverse.common;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

public record Paging(int page, int size) {

    public Paging {
        if (page < 0) {
            throw ApiException.invalid("page", "Sayfa numarası 0 ya da daha büyük olmalı.");
        }
        if (size < 1 || size > 100) {
            throw ApiException.invalid("size", "Sayfa boyutu 1 ile 100 arasında olmalı.");
        }
    }

    public <T> PageResponse<T> find(MongoTemplate mongo, Query query, Class<T> type) {
        long total = mongo.count(query, type);
        long offset = (long) page * size;
        // Sürücü atlama sayısını int olarak taşır; çok büyük sayfa numarası taşıp ilk sayfayı döndürmesin.
        List<T> items = offset >= total ? List.of() : mongo.find(Query.of(query).skip(offset).limit(size), type);
        return PageResponse.of(items, this, total);
    }
}
