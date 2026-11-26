package com.lab3.dw.controller;

import com.lab3.dw.model.ChangelogEntry;
import com.lab3.dw.service.ChangelogService;
import com.lab3.dw.service.WebhookNotifier;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/sync")
@RequiredArgsConstructor
public class SyncController {

    private final ChangelogService changelogService;
    private final WebhookNotifier webhookNotifier;


    /**
     * PULL: returnează toate modificările de la un timestamp dat.
     * 
     * GET /sync/updates?since=2025-11-20T10:00:00Z
     * GET /sync/updates/posts?since=2025-11-20T10:00:00Z
     */
    @GetMapping("/updates")
    public ResponseEntity<Map<String, Object>> getUpdates(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since) {
        
        Instant from = since != null ? since : Instant.EPOCH;
        List<ChangelogEntry> updates = changelogService.getUpdates(from);
        
        return ResponseEntity.ok(Map.of(
                "since", from.toString(),
                "now", Instant.now().toString(),
                "count", updates.size(),
                "updates", updates
        ));
    }

    @GetMapping("/updates/{entityType}")
    public ResponseEntity<Map<String, Object>> getUpdatesByType(
            @PathVariable String entityType,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since) {
        
        Instant from = since != null ? since : Instant.EPOCH;
        List<ChangelogEntry> updates = changelogService.getUpdatesByType(entityType, from);
        
        return ResponseEntity.ok(Map.of(
                "entityType", entityType,
                "since", from.toString(),
                "now", Instant.now().toString(),
                "count", updates.size(),
                "updates", updates
        ));
    }

        @PostMapping("/subscribe")
    public ResponseEntity<Map<String, String>> subscribe(@RequestBody Map<String, String> body) {
        String url = body.get("webhookUrl");
        if (url == null || url.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        webhookNotifier.subscribe(url);
        return ResponseEntity.ok(Map.of("status", "subscribed", "webhookUrl", url));
    }

    @DeleteMapping("/subscribe")
    public ResponseEntity<Map<String, String>> unsubscribe(@RequestBody Map<String, String> body) {
        String url = body.get("webhookUrl");
        if (url != null) webhookNotifier.unsubscribe(url);
        return ResponseEntity.ok(Map.of("status", "unsubscribed"));
    }

    @GetMapping("/subscribers/count")
    public ResponseEntity<Map<String, Integer>> subscriberCount() {
        return ResponseEntity.ok(Map.of("count", webhookNotifier.getSubscriberCount()));
    }
}