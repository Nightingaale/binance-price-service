package com.example.binancepriceservice.service;

import com.example.binancepriceservice.config.BinanceProperties;
import com.example.binancepriceservice.model.entity.PriceSnapshot;
import com.example.binancepriceservice.model.enums.Trend;
import com.example.binancepriceservice.repository.PriceSnapshotRepository;
import com.example.binancepriceservice.repository.mapper.PriceSnapshotMapper;
import com.example.binancepriceservice.service.exception.InsufficientTrendDataException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PriceServiceTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final Instant FROM = Instant.parse("2026-03-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-03-02T00:00:00Z");

    private final PriceSnapshotRepository repository = mock(PriceSnapshotRepository.class);
    private final PriceService service = new PriceService(repository,
            Mappers.getMapper(PriceSnapshotMapper.class), new BinanceProperties("http://localhost", SYMBOL));

    @ParameterizedTest
    @CsvSource({
            "100.00000000000000001, 100.00000000000000002, UPWARD",
            "100.00000000000000002, 100.00000000000000001, DOWNWARD",
            "100.00, 100.0000, FLAT"
    })
    void comparesFirstAndLastPricesWithoutLosingPrecision(String first, String last, Trend expected) {
        givenFirstAndLast(snapshot(first, FROM), snapshot(last, TO));
        assertThat(service.getPriceTrend(FROM, TO).trend()).isEqualTo(expected);
    }

    @Test
    void oneMeasurementIsNotAFlatTrend() {
        PriceSnapshot only = snapshot("100.01", FROM);
        givenFirstAndLast(only, only);
        assertThatThrownBy(() -> service.getPriceTrend(FROM, TO))
                .isInstanceOf(InsufficientTrendDataException.class);
    }

    @Test
    void reversedPeriodAndInvalidPageAreRejectedBeforeQueryingTheDatabase() {
        assertThatThrownBy(() -> service.getAveragePrice(TO, FROM)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getPriceHistory(FROM, TO, -1, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getPriceHistory(FROM, TO, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    private static PriceSnapshot snapshot(String price, Instant time) {
        return new PriceSnapshot(UUID.randomUUID(), SYMBOL, new BigDecimal(price), time);
    }

    private void givenFirstAndLast(PriceSnapshot first, PriceSnapshot last) {
        when(repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(SYMBOL, FROM, TO))
                .thenReturn(Optional.of(first));
        when(repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(SYMBOL, FROM, TO))
                .thenReturn(Optional.of(last));
    }
}
