package com.example.binancepriceservice.client.binance;

import java.math.BigDecimal;

public record BinanceAveragePriceResponse(long mins, BigDecimal price, long closeTime) {
}
