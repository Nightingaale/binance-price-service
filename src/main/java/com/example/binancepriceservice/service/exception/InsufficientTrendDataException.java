package com.example.binancepriceservice.service.exception;

public class InsufficientTrendDataException extends RuntimeException {

    public InsufficientTrendDataException(String symbol) {
        super("At least two snapshots are required to determine the trend for " + symbol);
    }
}
