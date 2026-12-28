package com.example.binancepriceservice.controller;

import com.example.binancepriceservice.model.dto.AveragePriceResponseDto;
import com.example.binancepriceservice.model.dto.PriceHistoryResponseDto;
import com.example.binancepriceservice.model.dto.PriceSnapshotDto;
import com.example.binancepriceservice.model.dto.PriceTrendResponseDto;
import com.example.binancepriceservice.service.PriceService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/prices")
@RequiredArgsConstructor
public class PriceController {

    private final PriceService priceService;

    @GetMapping("/latest")
    public PriceSnapshotDto getLatestPrice() {
        return priceService.getLatestPrice();
    }

    @GetMapping("/average")
    public AveragePriceResponseDto getAveragePrice(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return priceService.getAveragePrice(from, to);
    }

    @GetMapping
    public PriceHistoryResponseDto getPriceHistory(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        return priceService.getPriceHistory(from, to, page, size);
    }

    @GetMapping("/trend")
    public PriceTrendResponseDto getPriceTrend(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return priceService.getPriceTrend(from, to);
    }
}
