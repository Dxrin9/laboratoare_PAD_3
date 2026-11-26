package com.lab3.proxy.controller;

import com.lab3.proxy.discovery.ServiceDiscoveryClient;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final ServiceDiscoveryClient discoveryClient;

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        int instanceCount = discoveryClient.getHealthyInstances().size();
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "healthyBackends", instanceCount
        ));
    }
}