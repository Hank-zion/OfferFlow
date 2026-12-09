package com.offerflow.api.common;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Stable pagination envelope for the public API.
 *
 * <p>Serializing Spring Data's {@link Page} directly is discouraged because the JSON shape is not
 * guaranteed to stay stable between framework versions. This record exposes only the fields the
 * client needs and keeps the historic property names ({@code content}, {@code number}, {@code size},
 * {@code totalElements}, {@code totalPages}) so existing clients keep working.</p>
 */
public record PageResponse<T>(
        List<T> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static <S, T> PageResponse<T> from(Page<S> page, Function<S, T> mapper) {
        List<T> mapped = page.getContent().stream().map(mapper).toList();
        return new PageResponse<>(
                mapped,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
