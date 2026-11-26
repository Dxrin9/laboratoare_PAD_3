package com.lab3.proxy.controller;

import com.lab3.proxy.cache.CacheService;
import com.lab3.proxy.metrics.MetricsCollector;
import com.lab3.proxy.priority.PriorityQueueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/metrics")
@RequiredArgsConstructor
public class MetricsController {

    private final MetricsCollector metricsCollector;
    private final CacheService cacheService;
    private final PriorityQueueService priorityQueueService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> metrics() {
        Map<String, Object> result = new HashMap<>();
        result.put("timestamp", System.currentTimeMillis());
        
        // Latențe + counters
        result.put("requests", metricsCollector.snapshot());
        
        // Cache
        var cacheStats = cacheService.getStats();
        result.put("cache", Map.of(
                "hits", cacheStats.hits(),
                "misses", cacheStats.misses(),
                "hitRatio", Math.round(cacheStats.hitRatio() * 10000.0) / 100.0
        ));

        // Priority queue
        result.put("priorityQueue", Map.of(
                "high", priorityQueueService.getQueueSize(com.lab3.proxy.priority.Priority.HIGH),
                "normal", priorityQueueService.getQueueSize(com.lab3.proxy.priority.Priority.NORMAL),
                "low", priorityQueueService.getQueueSize(com.lab3.proxy.priority.Priority.LOW),
                "enqueued", priorityQueueService.getEnqueuedCount(),
                "processed", priorityQueueService.getProcessedCount()
        ));

        return ResponseEntity.ok(result);
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        metricsCollector.reset();
        return ResponseEntity.ok(Map.of("status", "reset"));
    }
}