package com.example.binancepriceservice.controller;

import com.example.binancepriceservice.service.DatabaseHealthService;
import com.example.binancepriceservice.service.exception.DatabaseUnavailableException;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class, properties = "DB_HEALTH_VALIDATION_TIMEOUT_SECONDS=5")
@Import(DatabaseHealthService.class)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class HealthControllerTest {

    private static final String HEALTH_PATH = "/api/v1/health";

    private final MockMvc mockMvc;

    @MockitoBean
    private DataSource dataSource;

    @Test
    void reportsDatabaseOutageAndRecoveryOnSubsequentRequests() throws Exception {
        Connection connection = mock(Connection.class);
        when(connection.isValid(5)).thenReturn(true);
        when(dataSource.getConnection())
                .thenReturn(connection)
                .thenThrow(new SQLException("Connection refused"))
                .thenReturn(connection);

        mockMvc.perform(get(HEALTH_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get(HEALTH_PATH))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Service Unavailable"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.detail").value("PostgreSQL is unavailable."))
                .andExpect(jsonPath("$.instance").value(HEALTH_PATH))
                .andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"))
                .andExpect(result -> assertInstanceOf(
                        DatabaseUnavailableException.class, result.getResolvedException()));

        mockMvc.perform(get(HEALTH_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        verify(connection, times(2)).close();
    }

    @Test
    void reportsServiceUnavailableWhenThePoolReturnsAnInvalidConnection() throws Exception {
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);

        mockMvc.perform(get(HEALTH_PATH))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"));

        verify(connection).isValid(5);
        verify(connection).close();
    }
}
