package com.example.binancepriceservice.service;

import com.example.binancepriceservice.service.exception.DatabaseUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseHealthService {

    private final DataSource dataSource;

    @Value("${database.health.validation-timeout-seconds}")
    private int validationTimeoutSeconds;

    public void checkAvailability() {
        try (Connection connection = dataSource.getConnection()) {
            if (!connection.isValid(validationTimeoutSeconds)) {
                log.error("Database connection is invalid");
                throw new DatabaseUnavailableException();
            }
        } catch (SQLException exception) {
            log.error("Database unavailable", exception);
            throw new DatabaseUnavailableException(exception);
        }
    }
}
