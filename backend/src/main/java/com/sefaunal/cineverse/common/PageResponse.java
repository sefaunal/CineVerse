package com.sefaunal.cineverse.common;

import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(List<T> items, int page, int size, long totalItems, long totalPages) {

    public static <T> PageResponse<T> of(List<T> items, Paging paging, long totalItems) {
        return new PageResponse<>(items, paging.page(), paging.size(), totalItems,
                Math.ceilDiv(totalItems, paging.size()));
    }

    public <R> PageResponse<R> map(Function<T, R> mapper) {
        return new PageResponse<>(items.stream().map(mapper).toList(), page, size, totalItems, totalPages);
    }
}
