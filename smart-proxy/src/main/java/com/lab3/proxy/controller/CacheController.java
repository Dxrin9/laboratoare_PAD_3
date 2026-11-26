package com.lab3.proxy.controller;

import com.lab3.proxy.cache.CacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/cache")
@RequiredArgsConstructor
public class CacheController {

    private final CacheService cacheService;

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        var stats = cacheService.getStats();
        return ResponseEntity.ok(Map.of(
                "hits", stats.hits(),
                "misses", stats.misses(),
                "hitRatio", Math.round(stats.hitRatio() * 10000.0) / 100.0 + "%"
        ));
    }

    @DeleteMapping("/flush")
    public ResponseEntity<Map<String, String>> flush() {
        cacheService.invalidatePattern("*");
        return ResponseEntity.ok(Map.of("status", "flushed"));
    }
}