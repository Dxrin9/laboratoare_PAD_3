package com.lab3.proxy.resilience;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Limitează câte request-uri simultane pot fi trimise la un backend.
 * Folosește semafor per backend (bulkhead pattern).
 */
@Slf4j
@Component
public class ConcurrencyLimiter {

    private static final int MAX_CONCURRENT_PER_BACKEND = 50;
    private static final long ACQUIRE_TIMEOUT_MS = 2000;  // max 2s așteptare

    private final ConcurrentHashMap<String, Semaphore> semaphores = new ConcurrentHashMap<>();

    /**
     * Încearcă să obțină un slot pentru backendId.
     * @return true dacă a obținut slot, false dacă timeout
     */
    public boolean tryAcquire(String backendId) {
        Semaphore semaphore = semaphores.computeIfAbsent(backendId,
                k -> new Semaphore(MAX_CONCURRENT_PER_BACKEND, true));
        try {
            boolean acquired = semaphore.tryAcquire(ACQUIRE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (!acquired) {
                log.warn("Concurrency limit reached for {} (max {})", backendId, MAX_CONCURRENT_PER_BACKEND);
            }
            return acquired;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Eliberează un slot. */
    public void release(String backendId) {
        Semaphore semaphore = semaphores.get(backendId);
        if (semaphore != null) {
            semaphore.release();
        }
    }

    public int getAvailablePermits(String backendId) {
        Semaphore semaphore = semaphores.get(backendId);
        return semaphore == null ? MAX_CONCURRENT_PER_BACKEND : semaphore.availablePermits();
    }
}