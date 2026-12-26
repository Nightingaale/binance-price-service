package com.example.binancepriceservice.scheduler;

import com.example.binancepriceservice.client.binance.BinanceClient;
import com.example.binancepriceservice.config.BinanceProperties;
import com.example.binancepriceservice.model.entity.PriceSnapshot;
import com.example.binancepriceservice.repository.mapper.BinanceAveragePriceMapper;
import com.example.binancepriceservice.repository.PriceSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PricePollingScheduler {

    private final BinanceClient client;
    private final BinanceAveragePriceMapper mapper;
    private final PriceSnapshotRepository repository;
    private final Clock clock;
    private final BinanceProperties properties;

    private PriceSnapshot pendingSnapshot;

    @Scheduled(fixedDelayString = "${binance.poll-interval}")
    public void poll() {
        String symbol = properties.symbol();
        try {
            if (pendingSnapshot != null) {
                savePendingSnapshot();
            }
            client.getAveragePrice(symbol).ifPresent(response -> {
                pendingSnapshot = mapper.toEntity(response, symbol, clock.instant(), UUID.randomUUID());
                savePendingSnapshot();
            });
        } catch (RuntimeException exception) {
            if (pendingSnapshot != null) {
                log.error("Failed to save poll {} for {}, retrying on the next tick",
                        pendingSnapshot.getPollId(), symbol, exception);
            } else {
                log.error("Failed to poll Binance for {}", symbol, exception);
            }
        }
    }

    private void savePendingSnapshot() {
        repository.insertIfAbsent(pendingSnapshot.getPollId(), pendingSnapshot.getSymbol(),
                pendingSnapshot.getPrice(), pendingSnapshot.getFetchedAt());
        pendingSnapshot = null;
    }
}
