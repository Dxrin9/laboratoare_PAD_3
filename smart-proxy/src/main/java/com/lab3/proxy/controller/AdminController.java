package com.lab3.proxy.controller;

import com.lab3.proxy.discovery.DwInstance;
import com.lab3.proxy.discovery.ServiceDiscoveryClient;
import com.lab3.proxy.resilience.CircuitBreaker;
import com.lab3.proxy.resilience.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ServiceDiscoveryClient discoveryClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    /** Listă backend-uri cu stare. */
    @GetMapping("/backends")
    public ResponseEntity<List<Map<String, Object>>> backends() {
        List<DwInstance> instances = discoveryClient.getHealthyInstances();
        List<Map<String, Object>> result = instances.stream()
                .map(inst -> {
                    CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(inst.getInstanceId());
                    return Map.<String, Object>of(
                            "id", inst.getInstanceId(),
                            "url", inst.getUrl(),
                            "status", inst.getStatus(),
                            "circuit", cb.getState().name(),
                            "failures", cb.getFailureCount()
                    );
                })
                .toList();
        return ResponseEntity.ok(result);
    }

    /** Forțează circuitul unui backend în OPEN (simulează "kill"). */
    @PostMapping("/circuit/{backendId}/open")
    public ResponseEntity<Map<String, String>> openCircuit(@PathVariable String backendId) {
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(backendId);
        // Forțează 5 eșecuri ca să deschidă circuitul
        for (int i = 0; i < 5; i++) {
            cb.recordFailure();
        }
        log.warn("Admin: forced circuit OPEN for {}", backendId);
        return ResponseEntity.ok(Map.of("status", "circuit opened", "backend", backendId));
    }

    /** Forțează circuitul în CLOSED (simulează "restart"). */
    @PostMapping("/circuit/{backendId}/close")
    public ResponseEntity<Map<String, String>> closeCircuit(@PathVariable String backendId) {
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(backendId);
        cb.reset();  // ← reset complet
        return ResponseEntity.ok(Map.of("status", "circuit closed", "backend", backendId));
    }

    /** Forțează refresh discovery. */
    @PostMapping("/refresh")
    public ResponseEntity<Map<String, String>> refresh() {
        discoveryClient.invalidate();
        return ResponseEntity.ok(Map.of("status", "refreshed"));
    }

    @PostMapping("/slow/{backendId}")
    public ResponseEntity<Map<String, String>> slowBackend(
            @PathVariable String backendId,
            @RequestParam(defaultValue = "3000") long delayMs) {
        
        // Găsește URL-ul backend-ului
        List<DwInstance> instances = discoveryClient.getHealthyInstances();
        DwInstance target = instances.stream()
                .filter(i -> i.getInstanceId().equals(backendId))
                .findFirst()
                .orElse(null);

        if (target == null) {
            return ResponseEntity.notFound().build();
        }

        // Trimite request către DW-ul respectiv
        RestTemplate restTemplate = new RestTemplate();
        String url = target.getUrl() + "/chaos/slow?delayMs=" + delayMs;
        try {
            restTemplate.postForObject(url, null, String.class);
            return ResponseEntity.ok(Map.of("status", "slow enabled", "backend", backendId, "delayMs", String.valueOf(delayMs)));
        } catch (Exception e) {
            return ResponseEntity.status(503).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/reset/{backendId}")
    public ResponseEntity<Map<String, String>> resetBackend(@PathVariable String backendId) {
        List<DwInstance> instances = discoveryClient.getHealthyInstances();
        DwInstance target = instances.stream()
                .filter(i -> i.getInstanceId().equals(backendId))
                .findFirst()
                .orElse(null);

        if (target == null) {
            return ResponseEntity.notFound().build();
        }

        RestTemplate restTemplate = new RestTemplate();
        String url = target.getUrl() + "/chaos/reset";
        try {
            restTemplate.postForObject(url, null, String.class);
            return ResponseEntity.ok(Map.of("status", "reset", "backend", backendId));
        } catch (Exception e) {
            return ResponseEntity.status(503).body(Map.of("error", e.getMessage()));
        }
    }
}