package com.example.binancepriceservice.controller;

import com.example.binancepriceservice.service.DatabaseHealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final DatabaseHealthService databaseHealthService;

    @GetMapping("/api/v1/health")
    public Map<String, String> getHealth() {
        databaseHealthService.checkAvailability();
        return Map.of("status", "UP");
    }
}
