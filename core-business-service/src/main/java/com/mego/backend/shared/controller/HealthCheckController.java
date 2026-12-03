package com.mego.backend.shared.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Healthcheck endpoint phục vụ Docker Compose / Kubernetes liveness & readiness probe.
 */
@RestController
public class HealthCheckController {

    /**
     * Trả về trạng thái hoạt động UP của core-business-service cho công cụ giám sát container.
     */
    @GetMapping("/actuator/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "core-business-service"
        ));
    }
}

