package com.lab3.proxy.controller;

import com.lab3.proxy.resilience.CircuitBreaker;
import com.lab3.proxy.resilience.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/circuit")
@RequiredArgsConstructor
public class ResilienceController {

    private final CircuitBreakerRegistry registry;

    @GetMapping("/status")
    public ResponseEntity<List<Map<String, Object>>> status() {
        List<Map<String, Object>> result = registry.getAll().values().stream()
                .map(cb -> Map.<String, Object>of(
                        "backend", cb.getBackendId(),
                        "state", cb.getState().name(),
                        "failures", cb.getFailureCount()
                ))
                .toList();
        return ResponseEntity.ok(result);
    }
}