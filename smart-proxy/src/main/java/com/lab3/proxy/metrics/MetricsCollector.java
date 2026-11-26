package com.lab3.proxy.metrics;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Colector de metrici thread-safe.
 * 
 * Stochează:
 *   - latențe per endpoint (histogramă cu bucket-uri)
 *   - counters (total, erori, per status)
 *   - per backend (dacă e specificat)
 */
@Slf4j
@Component
public class MetricsCollector {

    /**
     * Bucket-uri de latență (ms). Percentilele se calculează din histogramă.
     * Ex: dacă 50% din request-uri sunt în bucket-ul [10,25), p50 ≈ 15ms.
     */
    private static final long[] LATENCY_BUCKETS_MS = {
            1, 5, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10000, 30000
    };

    /** Metrici per endpoint (path template, ex: "GET /api/posts/{id}"). */
    private final Map<String, EndpointMetrics> endpointMetrics = new ConcurrentHashMap<>();

    /** Metrici globale. */
    private final LongAdder totalRequests = new LongAdder();
    private final LongAdder totalErrors = new LongAdder();
    private final LongAdder totalSuccess = new LongAdder();

    /** Înregistrează un request complet. */
    public void record(String endpoint, long latencyMs, int statusCode, String backendId) {
        totalRequests.increment();
        if (statusCode >= 500) {
            totalErrors.increment();
        } else {
            totalSuccess.increment();
        }

        // Per endpoint
        EndpointMetrics em = endpointMetrics.computeIfAbsent(endpoint, k -> new EndpointMetrics());
        em.record(latencyMs, statusCode, backendId);
    }

    /** Returnează un snapshot (toate metricile). */
    public Map<String, Object> snapshot() {
        Map<String, Object> result = new java.util.HashMap<>();
        
        // Globale
        long total = totalRequests.sum();
        result.put("totalRequests", total);
        result.put("totalSuccess", totalSuccess.sum());
        result.put("totalErrors", totalErrors.sum());
        result.put("errorRate", total == 0 ? 0.0 : 
                Math.round((double) totalErrors.sum() / total * 10000.0) / 100.0);

        // Per endpoint
        Map<String, Object> endpoints = new java.util.HashMap<>();
        endpointMetrics.forEach((path, em) -> {
            endpoints.put(path, em.snapshot());
        });
        result.put("endpoints", endpoints);

        // Global percentile (agregat peste toate endpoint-urile)
        result.put("global", globalPercentiles());

        return result;
    }

    /** Calculează percentilele globale (agregat). */
    private Map<String, Object> globalPercentiles() {
        // Adună toate bucket-urile din toate endpoint-urile
        long[] aggregated = new long[LATENCY_BUCKETS_MS.length + 1];
        AtomicLong totalCount = new AtomicLong(0);
        
        endpointMetrics.values().forEach(em -> {
            long[] buckets = em.getBuckets();
            for (int i = 0; i < buckets.length; i++) {
                aggregated[i] += buckets[i];
            }
            totalCount.addAndGet(em.getTotalCount());
        });

        long n = totalCount.get();
        if (n == 0) {
            return Map.of("count", 0, "p50", 0, "p95", 0, "p99", 0);
        }

        return Map.of(
                "count", n,
                "p50", percentile(aggregated, n, 50),
                "p95", percentile(aggregated, n, 95),
                "p99", percentile(aggregated, n, 99),
                "max", maxLatency(aggregated)
        );
    }

    public void reset() {
        totalRequests.reset();
        totalErrors.reset();
        totalSuccess.reset();
        endpointMetrics.clear();
        log.info("Metrics reset");
    }

    /** Calculează o percentilă din histogramă. */
    static long percentile(long[] buckets, long total, int p) {
        long target = (long) Math.ceil(total * p / 100.0);
        long cumulative = 0;
        for (int i = 0; i < buckets.length; i++) {
            cumulative += buckets[i];
            if (cumulative >= target) {
                // Returnează limita superioară a bucket-ului
                return i < LATENCY_BUCKETS_MS.length ? LATENCY_BUCKETS_MS[i] : LATENCY_BUCKETS_MS[LATENCY_BUCKETS_MS.length - 1];
            }
        }
        return LATENCY_BUCKETS_MS[LATENCY_BUCKETS_MS.length - 1];
    }

    static long maxLatency(long[] buckets) {
        for (int i = buckets.length - 1; i >= 0; i--) {
            if (buckets[i] > 0) {
                return i < LATENCY_BUCKETS_MS.length ? LATENCY_BUCKETS_MS[i] : LATENCY_BUCKETS_MS[LATENCY_BUCKETS_MS.length - 1];
            }
        }
        return 0;
    }

    /** Metrici per endpoint. */
    static class EndpointMetrics {
        private final long[] buckets = new long[LATENCY_BUCKETS_MS.length + 1];  // +1 pentru overflow (>30000)
        private final LongAdder count = new LongAdder();
        private final LongAdder errors = new LongAdder();
        private final Map<Integer, LongAdder> statusCounts = new ConcurrentHashMap<>();
        private final Map<String, LongAdder> backendCounts = new ConcurrentHashMap<>();

        synchronized void record(long latencyMs, int statusCode, String backendId) {
            count.increment();
            if (statusCode >= 500) errors.increment();
            
            // Bucket
            int idx = findBucket(latencyMs);
            buckets[idx]++;

            // Status counts
            statusCounts.computeIfAbsent(statusCode, k -> new LongAdder()).increment();

            // Backend counts
            if (backendId != null) {
                backendCounts.computeIfAbsent(backendId, k -> new LongAdder()).increment();
            }
        }

        private int findBucket(long latencyMs) {
            for (int i = 0; i < LATENCY_BUCKETS_MS.length; i++) {
                if (latencyMs <= LATENCY_BUCKETS_MS[i]) return i;
            }
            return LATENCY_BUCKETS_MS.length;  // overflow
        }

        synchronized long[] getBuckets() {
            return buckets.clone();
        }

        long getTotalCount() { return count.sum(); }

        synchronized Map<String, Object> snapshot() {
            long total = count.sum();
            Map<String, Object> result = new java.util.HashMap<>();
            result.put("count", total);
            result.put("errors", errors.sum());
            result.put("p50", percentile(buckets, total, 50));
            result.put("p95", percentile(buckets, total, 95));
            result.put("p99", percentile(buckets, total, 99));
            result.put("max", maxLatency(buckets));
            
            Map<String, Long> statuses = new java.util.HashMap<>();
            statusCounts.forEach((code, counter) -> statuses.put(String.valueOf(code), counter.sum()));
            result.put("statusCounts", statuses);

            Map<String, Long> backends = new java.util.HashMap<>();
            backendCounts.forEach((b, counter) -> backends.put(b, counter.sum()));
            result.put("backendCounts", backends);

            return result;
        }
    }
}