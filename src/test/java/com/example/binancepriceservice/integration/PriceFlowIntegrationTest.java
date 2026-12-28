package com.example.binancepriceservice.integration;

import com.example.binancepriceservice.repository.PriceSnapshotRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PriceFlowIntegrationTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final String API = "/api/v1/prices";
    private static final AtomicInteger REQUESTS = new AtomicInteger();

    @Container
    private static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:16.10-alpine");

    private static HttpServer exchange;
    private static Instant startedAt;

    @Autowired private TestRestTemplate http;
    @Autowired private PriceSnapshotRepository repository;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) throws IOException {
        startedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        exchange = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        exchange.createContext("/api/v3/avgPrice", PriceFlowIntegrationTest::exchangeResponse);
        exchange.start();
        properties.add("binance.base-url", () -> "http://127.0.0.1:" + exchange.getAddress().getPort());
        properties.add("binance.symbol", () -> SYMBOL);
        properties.add("binance.poll-interval", () -> "PT0.2S");
        properties.add("spring.datasource.url", DATABASE::getJdbcUrl);
        properties.add("spring.datasource.username", DATABASE::getUsername);
        properties.add("spring.datasource.password", DATABASE::getPassword);
    }

    @AfterAll
    static void stopExchange() {
        if (exchange != null) {
            exchange.stop(0);
        }
    }

    @Test
    void scheduledPricesSurviveAnExchangeErrorAndAreServedByAllFourEndpoints() {
        // A 503 between two real quotes must not erase the first or stop subsequent polling.
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc(SYMBOL)).isPresent()
                    .get().satisfies(snapshot -> assertThat(snapshot.getPrice()).isEqualByComparingTo("10.30"));
            assertThat(REQUESTS.get()).isGreaterThanOrEqualTo(4);
        });

        JsonNode latest = get(API + "/latest");
        assertThat(latest.path("symbol").asText()).isEqualTo(SYMBOL);
        assertThat(latest.path("price").isTextual()).isTrue();
        assertThat(new BigDecimal(latest.path("price").asText())).isEqualByComparingTo("10.30");
        String fetchedAt = latest.path("fetchedAt").asText();
        assertThat(fetchedAt).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z");
        assertThat(Instant.parse(fetchedAt)).isBetween(startedAt, Instant.now()); // local receipt, not exchange closeTime

        String range = "?from=2000-01-01T00:00:00Z&to=2099-12-31T23:59:59Z";
        JsonNode average = get(API + "/average" + range).path("averagePrice");
        assertThat(average.isNumber()).isTrue();
        assertThat(average.decimalValue()).isEqualByComparingTo("10.20");

        JsonNode first = get(API + range + "&page=0&size=1");
        assertThat(first.path("page").intValue()).isZero();
        assertThat(first.path("size").intValue()).isOne();
        assertThat(first.path("totalElements").longValue()).isEqualTo(2);
        assertThat(first.path("hasNext").booleanValue()).isTrue();
        assertThat(first.path("items").get(0)).isEqualTo(latest);
        JsonNode second = get(API + range + "&page=1&size=1");
        assertThat(new BigDecimal(second.path("items").get(0).path("price").asText())).isEqualByComparingTo("10.10");
        assertThat(second.path("hasNext").booleanValue()).isFalse();
        assertThat(get(API + "?from=2000-01-01T00:00:00Z&to=2000-01-02T00:00:00Z")
                .path("totalElements").asLong()).isZero();

        JsonNode trend = get(API + "/trend" + range);
        assertThat(trend.path("trend").asText()).isEqualTo("UPWARD");
        assertThat(trend.path("symbol").asText()).isEqualTo(SYMBOL);
        assertThat(trend.path("start_date").asText()).isEqualTo("2000-01-01");
        assertThat(trend.path("end_date").asText()).isEqualTo("2099-12-31");
    }

    @Test
    void samePollIdIsWrittenOnceButSeparatePollsAtTheSamePriceAreKept() {
        String symbol = "TESTUSDT";
        BigDecimal price = new BigDecimal("100.000000000000000001");
        Instant at = Instant.parse("2026-03-01T00:00:00Z");
        UUID id = UUID.randomUUID();
        repository.insertIfAbsent(id, symbol, price, at);
        repository.insertIfAbsent(id, symbol, price, at);
        repository.insertIfAbsent(UUID.randomUUID(), symbol, price, at);

        var rows = repository.findBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(
                symbol, at, at, PageRequest.of(0, 10));
        assertThat(rows.getTotalElements()).isEqualTo(2);
        assertThat(repository.findAveragePrice(symbol, at, at).orElseThrow()).isEqualByComparingTo(price);
    }

    private JsonNode get(String path) {
        ResponseEntity<JsonNode> response = http.getForEntity(path, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }

    private static void exchangeResponse(HttpExchange request) throws IOException {
        try {
            if (!"GET".equals(request.getRequestMethod())
                    || !("symbol=" + SYMBOL).equals(request.getRequestURI().getQuery())) {
                send(request, 400, "{\"code\":-1121,\"msg\":\"Invalid symbol\"}");
                return;
            }
            switch (REQUESTS.incrementAndGet()) {
                case 1 -> send(request, 200, "{\"mins\":5,\"price\":\"10.10\",\"closeTime\":1000}");
                case 2 -> send(request, 503, "{\"code\":-1000,\"msg\":\"Temporary outage\"}");
                case 3 -> send(request, 200, "{\"mins\":5,\"price\":\"10.30\",\"closeTime\":2000}");
                default -> {
                    request.getResponseHeaders().set("Retry-After", "3600");
                    send(request, 429, "{\"code\":-1003,\"msg\":\"Rate limited\"}");
                }
            }
        } finally {
            request.close();
        }
    }

    private static void send(HttpExchange request, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        request.getResponseHeaders().set("Content-Type", "application/json");
        request.sendResponseHeaders(status, bytes.length);
        request.getResponseBody().write(bytes);
    }
}
