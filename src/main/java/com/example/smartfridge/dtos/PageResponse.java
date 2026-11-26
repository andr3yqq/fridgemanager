package com.example.smartfridge.dtos;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;

/**
 * Stable JSON shape for paginated lists.
 *
 * @param totalElements total number of matches, or {@code null} for endpoints that only know whether more exist
 * @param totalPages    total number of pages, or {@code null} likewise
 * @param last          whether this is the last page
 */
public record PageResponse<T>(
        List<T> content, int page, int size, Long totalElements, Integer totalPages, boolean last) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast());
    }

    public static <T> PageResponse<T> of(Slice<T> slice) {
        return new PageResponse<>(slice.getContent(), slice.getNumber(), slice.getSize(), null, null, slice.isLast());
    }
}
