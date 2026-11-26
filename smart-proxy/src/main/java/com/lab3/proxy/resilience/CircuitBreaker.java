package com.lab3.proxy.resilience;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Circuit Breaker per backend (DW instance).
 * 
 * Stări:
 *   CLOSED    — normal, request-urile trec
 *   OPEN      — blocat, request-urile sunt respinse imediat (fallback)
 *   HALF_OPEN — test, lasă 1 request să treacă; dacă reușește → CLOSED, dacă eșuează → OPEN
 */
@Slf4j
public class CircuitBreaker {

    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final String backendId;

    private final int failureThreshold;     // câte eșecuri consecutive → OPEN
    private final long openTimeoutMs;       // cât stai în OPEN înainte de HALF_OPEN
    private final int halfOpenMaxCalls;     // câte request-uri de test în HALF_OPEN

    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicInteger halfOpenCalls = new AtomicInteger(0);
    private volatile Instant openedAt;

    public CircuitBreaker(String backendId, int failureThreshold, long openTimeoutMs, int halfOpenMaxCalls) {
        this.backendId = backendId;
        this.failureThreshold = failureThreshold;
        this.openTimeoutMs = openTimeoutMs;
        this.halfOpenMaxCalls = halfOpenMaxCalls;
    }

    /**
     * Verifică dacă request-ul poate trece.
     * Aruncă CircuitOpenException dacă circuitul e OPEN.
     */
    public void acquirePermission() throws CircuitOpenException {
        State current = state.get();
        
        if (current == State.CLOSED) {
            return;  // OK, treci
        }
        
        if (current == State.OPEN) {
            // Verifică dacă a trecut timpul de reset
            if (Instant.now().toEpochMilli() - openedAt.toEpochMilli() >= openTimeoutMs) {
                // Treci în HALF_OPEN
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    halfOpenCalls.set(0);
                    log.info("[{}] Circuit → HALF_OPEN (timeout expired)", backendId);
                }
                // Continuă la verificarea HALF_OPEN
                current = state.get();
            } else {
                throw new CircuitOpenException(backendId, 
                        "Circuit OPEN, retry in " + (openTimeoutMs - (Instant.now().toEpochMilli() - openedAt.toEpochMilli())) + "ms");
            }
        }
        
        if (current == State.HALF_OPEN) {
            int calls = halfOpenCalls.incrementAndGet();
            if (calls > halfOpenMaxCalls) {
                throw new CircuitOpenException(backendId, "Circuit HALF_OPEN, max test calls exceeded");
            }
        }
    }

    /** Înregistrează un succes. */
    public void recordSuccess() {
        State current = state.get();
        if (current == State.HALF_OPEN) {
            if (state.compareAndSet(State.HALF_OPEN, State.CLOSED)) {
                failureCount.set(0);
                halfOpenCalls.set(0);
                log.info("[{}] Circuit → CLOSED (recovered)", backendId);
            }
        } else if (current == State.CLOSED) {
            failureCount.set(0);
        }
    }

    /** Înregistrează un eșec. */
    public void recordFailure() {
        int failures = failureCount.incrementAndGet();
        State current = state.get();
        
        if (current == State.HALF_OPEN) {
            // Eșec în HALF_OPEN → înapoi în OPEN
            if (state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                openedAt = Instant.now();
                log.warn("[{}] Circuit → OPEN (failed in HALF_OPEN)", backendId);
            }
        } else if (current == State.CLOSED && failures >= failureThreshold) {
            // Prea multe eșecuri → OPEN
            if (state.compareAndSet(State.CLOSED, State.OPEN)) {
                openedAt = Instant.now();
                log.warn("[{}] Circuit → OPEN ({} consecutive failures)", backendId, failures);
            }
        }
    }

    public State getState() { return state.get(); }
    public int getFailureCount() { return failureCount.get(); }
    public String getBackendId() { return backendId; }

    /** Excepție aruncată când circuitul e OPEN. */
    public static class CircuitOpenException extends RuntimeException {
        private final String backendId;
        public CircuitOpenException(String backendId, String message) {
            super(message);
            this.backendId = backendId;
        }
        public String getBackendId() { return backendId; }
    }

    public void reset() {
        state.set(State.CLOSED);
        failureCount.set(0);
        halfOpenCalls.set(0);
        log.info("[{}] Circuit manually reset to CLOSED", backendId);
    }
}