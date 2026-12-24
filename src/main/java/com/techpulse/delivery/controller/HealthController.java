package com.techpulse.delivery.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.techpulse.delivery.service.StatsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/health")
@Tag(name = "Health", description = "Public health check endpoint for deployment monitoring")
public class HealthController {

    private final StatsService statsService;

    public HealthController(StatsService statsService) {
        this.statsService = statsService;
    }

    @Operation(summary = "Service and database health status")
    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        boolean dbUp = statsService.isDatabaseHealthy();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", dbUp ? "UP" : "DEGRADED");
        body.put("service", "news-delivery-service");
        body.put("database", dbUp ? "UP" : "DOWN");
        body.put("checkedAt", OffsetDateTime.now(ZoneOffset.UTC).toString());
        return ResponseEntity.status(dbUp ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
