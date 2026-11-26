package com.lab3.dw.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@RestController
@RequestMapping("/chaos")
public class ChaosController {

    // Latența artificială în milisecunde (0 = oprit)
    private final AtomicLong delayMs = new AtomicLong(0);

    @PostMapping("/slow")
    public ResponseEntity<Map<String, Object>> setSlow(@RequestParam long delayMs) {
        this.delayMs.set(delayMs);
        log.warn("Chaos: latency injection set to {}ms", delayMs);
        return ResponseEntity.ok(Map.of("delayMs", delayMs, "status", "enabled"));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        this.delayMs.set(0);
        log.info("Chaos: latency injection disabled");
        return ResponseEntity.ok(Map.of("status", "disabled"));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of("delayMs", delayMs.get()));
    }

    /** Metodă apelată de controllerele normale pentru a aplica delay-ul. */
    public void applyDelay() {
        long delay = delayMs.get();
        if (delay > 0) {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}