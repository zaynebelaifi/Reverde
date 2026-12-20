package com.reverde.recovery.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record PageResult<T>(List<T> content, int page, int size, long totalElements,
                            int totalPages, boolean hasNext, boolean hasPrevious) {
    public static <T> PageResult<T> from(Page<T> source) {
        return new PageResult<>(source.getContent(), source.getNumber(), source.getSize(),
            source.getTotalElements(), source.getTotalPages(), source.hasNext(), source.hasPrevious());
    }
}
