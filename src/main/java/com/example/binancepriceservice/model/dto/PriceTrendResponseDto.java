package com.example.binancepriceservice.model.dto;

import com.example.binancepriceservice.model.enums.Trend;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record PriceTrendResponseDto(
        String symbol,
        @JsonProperty("start_date") @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate startDate,
        @JsonProperty("end_date") @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate endDate,
        Trend trend
) {
}
