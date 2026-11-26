package com.lab3.proxy.resilience;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Token Bucket Rate Limiter per client (IP).
 * 
 * Fiecare client are un bucket cu:
 *   - capacity = max request-uri burst
 *   - refillRate = tokeni adăugați per secundă
 * 
 * La fiecare request:
 *   - se adaugă tokeni în funcție de timpul scurs
 *   - dacă există token → consumă 1, permite
 *   - dacă nu → reject (429)
 */
@Slf4j
public class TokenBucketRateLimiter {

    private final int capacity;
    private final double refillRatePerSecond;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketRateLimiter(int capacity, double refillRatePerSecond) {
        this.capacity = capacity;
        this.refillRatePerSecond = refillRatePerSecond;
    }

    /**
     * Încearcă să consume un token pentru clientId.
     * @return true dacă request-ul e permis, false dacă e rate-limited
     */
    public boolean tryConsume(String clientId) {
        Bucket bucket = buckets.computeIfAbsent(clientId, k -> new Bucket(capacity));
        return bucket.tryConsume(capacity, refillRatePerSecond);
    }

    /** Returnează câți tokeni mai are clientul (pentru header-uri informative). */
    public int getAvailableTokens(String clientId) {
        Bucket bucket = buckets.get(clientId);
        return bucket == null ? capacity : bucket.getAvailable(capacity, refillRatePerSecond);
    }

    private static class Bucket {
        private double tokens;
        private long lastRefillNanos;

        Bucket(int capacity) {
            this.tokens = capacity;
            this.lastRefillNanos = System.nanoTime();
        }

        synchronized boolean tryConsume(int capacity, double refillRate) {
            refill(capacity, refillRate);
            if (tokens >= 1.0) {
                tokens -= 1.0;
                return true;
            }
            return false;
        }

        synchronized int getAvailable(int capacity, double refillRate) {
            refill(capacity, refillRate);
            return (int) Math.floor(tokens);
        }

        private void refill(int capacity, double refillRate) {
            long now = System.nanoTime();
            double elapsedSeconds = (now - lastRefillNanos) / 1_000_000_000.0;
            tokens = Math.min(capacity, tokens + elapsedSeconds * refillRate);
            lastRefillNanos = now;
        }
    }
}