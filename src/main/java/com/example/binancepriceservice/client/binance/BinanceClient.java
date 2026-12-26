package com.example.binancepriceservice.client.binance;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class BinanceClient {

    private final RestClient binanceRestClient;
    private final Clock clock;

    @Value("${binance.too-many-requests-code}")
    private int tooManyRequestsCode;

    @Value("${binance.ip-banned-status}")
    private int ipBannedStatus;

    @Value("${binance.rate-limit-fallback}")
    private Duration rateLimitFallback;

    @Value("${binance.ban-fallback}")
    private Duration banFallback;

    private Instant retryAt = Instant.MIN;

    public Optional<BinanceAveragePriceResponse> getAveragePrice(String symbol) {
        if (clock.instant().isBefore(retryAt)) {
            return Optional.empty();
        }

        try {
            return binanceRestClient.get()
                    .uri("/api/v3/avgPrice?symbol={symbol}", symbol)
                    .exchange((request, response) -> readResponse(symbol, response));
        } catch (RestClientException exception) {
            log.warn("Could not fetch Binance average price for {}: {}", symbol, exception.getMessage());
            return Optional.empty();
        }
    }

    private Optional<BinanceAveragePriceResponse> readResponse(
            String symbol, ConvertibleClientHttpResponse response
    ) throws IOException {
        int status = response.getStatusCode().value();
        HttpHeaders headers = response.getHeaders();
        log.debug("Binance HTTP {}, used request weight (1m): {}",
                status, headers.getFirst("X-MBX-USED-WEIGHT-1M"));
        if (status != HttpStatus.OK.value()) {
            handleError(symbol, status, response);
            return Optional.empty();
        }

        BinanceAveragePriceResponse body = response.bodyTo(BinanceAveragePriceResponse.class);
        if (body == null || body.price() == null || body.price().signum() <= 0
                || body.mins() <= 0 || body.closeTime() <= 0) {
            log.warn("Invalid average price response for {}", symbol);
            return Optional.empty();
        }
        return Optional.of(body);
    }

    private void handleError(String symbol, int status, ConvertibleClientHttpResponse response) {
        String retryAfter = response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
        if (status == HttpStatus.TOO_MANY_REQUESTS.value() || status == ipBannedStatus
                || status == HttpStatus.FORBIDDEN.value() || retryAfter != null) {
            retryAt = retryDeadline(retryAfter, status);
            log.warn("Binance HTTP {} for {}, pausing requests until {}", status, symbol, retryAt);
            return;
        }

        BinanceErrorResponse error = response.bodyTo(BinanceErrorResponse.class);
        if (error != null && error.code() == tooManyRequestsCode) {
            retryAt = clock.instant().plus(rateLimitFallback);
        }
        log.warn("Binance HTTP {} for {}: {}", status, symbol, error);
    }

    private Instant retryDeadline(String retryAfter, int status) {
        Instant now = clock.instant();
        if (retryAfter != null) {
            try {
                long seconds = Long.parseLong(retryAfter.strip());
                if (seconds > 0) {
                    return now.plusSeconds(seconds);
                }
            } catch (NumberFormatException | DateTimeException | ArithmeticException exception) {
                log.warn("Invalid Retry-After header from Binance");
            }
        }
        return now.plus(status == ipBannedStatus ? banFallback : rateLimitFallback);
    }
}
