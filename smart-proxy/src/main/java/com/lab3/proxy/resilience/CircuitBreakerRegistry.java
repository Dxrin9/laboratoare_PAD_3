package com.lab3.proxy.resilience;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class CircuitBreakerRegistry {

    private static final int FAILURE_THRESHOLD = 5;
    private static final long OPEN_TIMEOUT_MS = 30_000;
    private static final int HALF_OPEN_MAX_CALLS = 1;

    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    public CircuitBreaker getOrCreate(String backendId) {
        return breakers.computeIfAbsent(backendId,
                id -> new CircuitBreaker(id, FAILURE_THRESHOLD, OPEN_TIMEOUT_MS, HALF_OPEN_MAX_CALLS));
    }

    public Map<String, CircuitBreaker> getAll() {
        return Map.copyOf(breakers);
    }
}