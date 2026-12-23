package com.example.binancepriceservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Objects;

@ConfigurationProperties("binance")
public record BinanceProperties(String baseUrl, String symbol) {

    public BinanceProperties {
        Objects.requireNonNull(baseUrl, "binance.base-url must be configured");
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("binance.symbol must not be blank");
        }
        symbol = symbol.strip();
    }
}
