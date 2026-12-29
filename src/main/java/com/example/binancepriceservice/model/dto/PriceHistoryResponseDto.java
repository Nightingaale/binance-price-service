package com.example.binancepriceservice.model.dto;

import java.util.List;

public record PriceHistoryResponseDto(
        List<PriceSnapshotDto> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {
}
