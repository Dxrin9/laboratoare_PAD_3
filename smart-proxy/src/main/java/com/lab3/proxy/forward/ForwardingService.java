package com.lab3.proxy.forward;

import com.lab3.proxy.balancer.LoadBalancer;
import com.lab3.proxy.balancer.RoundRobinBalancer;
import com.lab3.proxy.discovery.DwInstance;
import com.lab3.proxy.resilience.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForwardingService {

    private final LoadBalancer loadBalancer;
    private final RequestForwarder forwarder;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final ConcurrencyLimiter concurrencyLimiter;
    private final RetryPolicy retryPolicy = new RetryPolicy(3, 100, 2000);

    public ResponseEntity<byte[]> forwardWithResilience(String method, String path, byte[] body,
                                                        HttpHeaders headers, List<DwInstance> instances,
                                                        boolean idempotent, String targetBackendId) {
        int maxAttempts = idempotent ? retryPolicy.getMaxAttempts() : 1;

        // ===== BROADCAST pentru GET /api/users =====
        if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/users") && targetBackendId == null) {
            return broadcastToAllBlocs(method, path, body, headers, instances);
        }

        // Target shard specific
        if (targetBackendId != null) {
            List<DwInstance> candidate = instances.stream()
                    .filter(i -> targetBackendId.equals(i.getBlocId()))
                    .toList();
            if (candidate.isEmpty()) {
                log.warn("Target bloc {} unavailable, fallback to any", targetBackendId);
                candidate = instances;
            }
            return forwardToBackends(method, path, body, headers, candidate, maxAttempts);
        }

        // Broadcast pentru GET fără userId (feed global)
        if ("GET".equalsIgnoreCase(method) && !instances.isEmpty()) {
            return broadcastToAllBlocs(method, path, body, headers, instances);
        }

        // Fallback: forward normal
        return forwardToBackends(method, path, body, headers, instances, maxAttempts);
    }

    /**
     * Broadcast la toate blocurile, adună rezultatele JSON și le concatenează.
     */
    private ResponseEntity<byte[]> broadcastToAllBlocs(String method, String path, byte[] body,
                                                        HttpHeaders headers, List<DwInstance> instances) {
        // Grupează instanțele pe blocuri (un singur DW per bloc — primary)
        Map<String, DwInstance> primaryPerBloc = new HashMap<>();
        for (DwInstance inst : instances) {
            if ("primary".equals(inst.getRole()) && inst.getBlocId() != null) {
                primaryPerBloc.putIfAbsent(inst.getBlocId(), inst);
            }
        }

        if (primaryPerBloc.isEmpty()) {
            return null;
        }

        // Trimite request-uri în paralel
        List<CompletableFuture<ResponseEntity<byte[]>>> futures = primaryPerBloc.values().stream()
                .map(instance -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return forwarder.forward(instance, method, path, body, headers);
                    } catch (Exception e) {
                        log.warn("Broadcast to {} failed: {}", instance.getInstanceId(), e.getMessage());
                        return null;
                    }
                }))
                .toList();

        // Adună rezultatele
        List<byte[]> results = new ArrayList<>();
        for (CompletableFuture<ResponseEntity<byte[]>> future : futures) {
            try {
                ResponseEntity<byte[]> response = future.get(10, TimeUnit.SECONDS);
                if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    results.add(response.getBody());
                }
            } catch (Exception e) {
                log.warn("Broadcast future failed: {}", e.getMessage());
            }
        }

        // Concatenează JSON arrays: [a,b] + [c,d] → [a,b,c,d]
        if (results.isEmpty()) {
            return ResponseEntity.ok("[]".getBytes());
        }

        StringBuilder merged = new StringBuilder("[");
        boolean first = true;
        for (byte[] result : results) {
            String json = new String(result).trim();
            if (json.startsWith("[") && json.endsWith("]")) {
                String inner = json.substring(1, json.length() - 1).trim();
                if (!inner.isEmpty()) {
                    if (!first) merged.append(",");
                    merged.append(inner);
                    first = false;
                }
            }
        }
        merged.append("]");

        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(merged.toString().getBytes());
    }

    private ResponseEntity<byte[]> forwardToBackends(String method, String path, byte[] body,
                                                      HttpHeaders headers, List<DwInstance> candidates,
                                                      int maxAttempts) {
        List<DwInstance> remaining = candidates;
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            if (attempt > 0) retryPolicy.sleep(attempt - 1);

            List<DwInstance> available = remaining.stream()
                    .filter(i -> isCircuitClosed(i.getInstanceId()))
                    .toList();
            if (available.isEmpty()) return null;

            DwInstance instance;
            try {
                instance = loadBalancer.choose(available);
            } catch (RoundRobinBalancer.NoAvailableBackendException e) {
                return null;
            }

            CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(instance.getInstanceId());
            try { cb.acquirePermission(); } catch (CircuitBreaker.CircuitOpenException e) { continue; }

            if (!concurrencyLimiter.tryAcquire(instance.getInstanceId())) continue;

            try {
                ResponseEntity<byte[]> response = forwarder.forward(instance, method, path, body, headers);
                cb.recordSuccess();
                return response;
            } catch (Exception e) {
                cb.recordFailure();
                remaining = remaining.stream()
                        .filter(i -> !i.getInstanceId().equals(instance.getInstanceId()))
                        .toList();
            } finally {
                concurrencyLimiter.release(instance.getInstanceId());
            }
        }
        return null;
    }

    private boolean isCircuitClosed(String backendId) {
        CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(backendId);
        if (cb.getState() == CircuitBreaker.State.OPEN) {
            try { cb.acquirePermission(); return true; }
            catch (CircuitBreaker.CircuitOpenException e) { return false; }
        }
        return true;
    }
}