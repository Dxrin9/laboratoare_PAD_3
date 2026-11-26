package com.lab3.proxy.resilience;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ThreadLocalRandom;

@Slf4j
public class RetryPolicy {

    private final int maxAttempts;
    private final long baseDelayMs;
    private final long maxDelayMs;

    public RetryPolicy(int maxAttempts, long baseDelayMs, long maxDelayMs) {
        this.maxAttempts = maxAttempts;
        this.baseDelayMs = baseDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    public int getMaxAttempts() { return maxAttempts; }

    /**
     * Calculează delay-ul pentru o încercare (0-indexed).
     * Formula: min(maxDelay, base * 2^attempt) cu full jitter.
     */
    public long calculateDelay(int attempt) {
        long exponential = baseDelayMs * (1L << attempt);  // base * 2^attempt
        long capped = Math.min(exponential, maxDelayMs);
        // Full jitter: random(0, capped)
        return ThreadLocalRandom.current().nextLong(0, capped + 1);
    }

    public void sleep(int attempt) {
        long delay = calculateDelay(attempt);
        log.debug("Retry attempt {} after {}ms", attempt + 1, delay);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}