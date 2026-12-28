package com.example.binancepriceservice.service.exception;

public class DatabaseUnavailableException extends RuntimeException {

    public DatabaseUnavailableException() {
        this(null);
    }

    public DatabaseUnavailableException(Throwable cause) {
        super("PostgreSQL is unavailable.", cause);
    }
}
