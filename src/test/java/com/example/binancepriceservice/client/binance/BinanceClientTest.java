package com.example.binancepriceservice.client.binance;

import lombok.RequiredArgsConstructor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RestClientTest(value = BinanceClient.class, properties = {
        "BINANCE_RATE_LIMIT_FALLBACK=PT7S",
        "BINANCE_BAN_FALLBACK=PT12S"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class BinanceClientTest {

    private final BinanceClient client;
    private final MockRestServiceServer exchange;

    @MockitoBean
    private Clock clock;

    @TestConfiguration(proxyBeanMethods = false)
    static class ClientConfig {

        @Bean
        RestClient binanceRestClient(RestClient.Builder builder) {
            return builder.baseUrl("http://exchange.test").build();
        }
    }

    @ParameterizedTest
    @CsvSource({
            "429, 5, 5",
            "418, 5, 5",
            "429, , 7",
            "418, invalid, 12",
            "400, , 7"
    })
    void resumesAtRetryAfterOrConfiguredFallback(int status, String retryAfter, int delaySeconds) {
        String uri = "http://exchange.test/api/v3/avgPrice?symbol=BNBUSDT";
        Instant start = Instant.parse("2026-03-01T00:00:00Z");
        when(clock.instant()).thenReturn(start);
        var error = withStatus(HttpStatusCode.valueOf(status));
        if (retryAfter != null) {
            error.header(HttpHeaders.RETRY_AFTER, retryAfter);
        }
        if (status == 400) {
            error.contentType(MediaType.APPLICATION_JSON).body("{\"code\":-1003,\"msg\":\"Rate limited\"}");
        }
        exchange.expect(requestTo(uri)).andExpect(method(HttpMethod.GET)).andRespond(error);
        exchange.expect(requestTo(uri)).andRespond(withSuccess(
                "{\"mins\":5,\"price\":\"123.00000001\",\"closeTime\":1000}", MediaType.APPLICATION_JSON));

        assertThat(client.getAveragePrice("BNBUSDT")).isEmpty();
        when(clock.instant()).thenReturn(start.plusSeconds(delaySeconds - 1));
        assertThat(client.getAveragePrice("BNBUSDT")).isEmpty();
        when(clock.instant()).thenReturn(start.plusSeconds(delaySeconds));
        assertThat(client.getAveragePrice("BNBUSDT")).get()
                .extracting(BinanceAveragePriceResponse::price)
                .isEqualTo(new BigDecimal("123.00000001"));
        exchange.verify();
    }
}
