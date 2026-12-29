package com.example.binancepriceservice.scheduler;

import com.example.binancepriceservice.client.binance.BinanceAveragePriceResponse;
import com.example.binancepriceservice.client.binance.BinanceClient;
import com.example.binancepriceservice.config.BinanceProperties;
import com.example.binancepriceservice.repository.PriceSnapshotRepository;
import com.example.binancepriceservice.repository.mapper.BinanceAveragePriceMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PricePollingSchedulerTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final Instant FETCHED_AT = Instant.parse("2026-03-01T00:00:00Z");
    private static final BigDecimal PRICE = new BigDecimal("123.00000001");
    private static final BinanceAveragePriceResponse SAMPLE = new BinanceAveragePriceResponse(5, PRICE, 1_000);

    private final BinanceClient client = mock(BinanceClient.class);
    private final PriceSnapshotRepository repository = mock(PriceSnapshotRepository.class);
    private final PricePollingScheduler scheduler = new PricePollingScheduler(client,
            Mappers.getMapper(BinanceAveragePriceMapper.class), repository,
            Clock.fixed(FETCHED_AT, ZoneOffset.UTC), new BinanceProperties("http://localhost", SYMBOL));

    @Test
    void failedFetchDoesNotWriteAndNextTickCanStillSave() {
        when(client.getAveragePrice(SYMBOL)).thenReturn(Optional.empty()).thenReturn(Optional.of(SAMPLE));
        scheduler.poll();
        verifyNoInteractions(repository);

        scheduler.poll();
        verify(repository).insertIfAbsent(any(UUID.class), eq(SYMBOL), eq(PRICE), eq(FETCHED_AT));
    }

    @Test
    void retriesAnUnconfirmedWriteWithItsOriginalIdAndTimestamp() {
        when(client.getAveragePrice(SYMBOL)).thenReturn(Optional.of(SAMPLE)).thenReturn(Optional.empty());
        doThrow(new DataAccessResourceFailureException("no acknowledgement"))
                .doNothing().when(repository).insertIfAbsent(any(), any(), any(), any());

        scheduler.poll();
        scheduler.poll();

        var ids = ArgumentCaptor.forClass(UUID.class);
        verify(repository, times(2)).insertIfAbsent(ids.capture(), eq(SYMBOL), eq(PRICE), eq(FETCHED_AT));
        assertThat(ids.getAllValues().get(0)).isEqualTo(ids.getAllValues().get(1));
    }
}
