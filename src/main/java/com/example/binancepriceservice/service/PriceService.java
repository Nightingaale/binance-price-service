package com.example.binancepriceservice.service;

import com.example.binancepriceservice.config.BinanceProperties;
import com.example.binancepriceservice.model.dto.AveragePriceResponseDto;
import com.example.binancepriceservice.model.dto.PriceHistoryResponseDto;
import com.example.binancepriceservice.model.dto.PriceSnapshotDto;
import com.example.binancepriceservice.model.dto.PriceTrendResponseDto;
import com.example.binancepriceservice.model.entity.PriceSnapshot;
import com.example.binancepriceservice.model.enums.Trend;
import com.example.binancepriceservice.repository.mapper.PriceSnapshotMapper;
import com.example.binancepriceservice.repository.PriceSnapshotRepository;
import com.example.binancepriceservice.service.exception.InsufficientTrendDataException;
import com.example.binancepriceservice.service.exception.PriceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class PriceService {

    private final PriceSnapshotRepository repository;
    private final PriceSnapshotMapper mapper;
    private final BinanceProperties properties;

    public PriceSnapshotDto getLatestPrice() {
        String symbol = properties.symbol();
        return repository.findFirstBySymbolOrderByFetchedAtDescIdDesc(symbol)
                .map(mapper::toDto)
                .orElseThrow(() -> new PriceNotFoundException("No snapshots found for " + symbol));
    }

    public AveragePriceResponseDto getAveragePrice(Instant from, Instant to) {
        validatePeriod(from, to);
        String symbol = properties.symbol();
        return repository.findAveragePrice(symbol, from, to)
                .map(AveragePriceResponseDto::new)
                .orElseThrow(() -> new PriceNotFoundException(
                        "No snapshots found for " + symbol + " in the requested period"));
    }

    public PriceHistoryResponseDto getPriceHistory(Instant from, Instant to, int page, int size) {
        validatePeriod(from, to);
        PageRequest request = PageRequest.of(page, size);
        Page<PriceSnapshotDto> snapshots = repository
                .findBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(properties.symbol(), from, to, request)
                .map(mapper::toDto);

        return new PriceHistoryResponseDto(
                snapshots.getContent(),
                snapshots.getNumber(),
                snapshots.getSize(),
                snapshots.getTotalElements(),
                snapshots.hasNext()
        );
    }

    public PriceTrendResponseDto getPriceTrend(Instant from, Instant to) {
        validatePeriod(from, to);
        String symbol = properties.symbol();
        PriceSnapshot first = repository
                .findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(symbol, from, to)
                .orElseThrow(() -> new InsufficientTrendDataException(symbol));
        PriceSnapshot last = repository
                .findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(symbol, from, to)
                .filter(snapshot -> !snapshot.getPollId().equals(first.getPollId()))
                .orElseThrow(() -> new InsufficientTrendDataException(symbol));

        return new PriceTrendResponseDto(
                symbol,
                LocalDate.ofInstant(from, ZoneOffset.UTC),
                LocalDate.ofInstant(to, ZoneOffset.UTC),
                determineTrend(first.getPrice(), last.getPrice())
        );
    }

    private static Trend determineTrend(BigDecimal firstPrice, BigDecimal lastPrice) {
        int comparison = lastPrice.compareTo(firstPrice);
        if (comparison > 0) {
            return Trend.UPWARD;
        }
        if (comparison < 0) {
            return Trend.DOWNWARD;
        }
        return Trend.FLAT;
    }

    private static void validatePeriod(Instant from, Instant to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Both from and to are required and from must not be after to");
        }
    }
}
