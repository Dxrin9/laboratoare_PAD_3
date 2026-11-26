package com.lab3.dw.controller;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final MongoTemplate mongoTemplate;

    // Constructor injection (mai curat decât @Autowired pe field)
    public HealthController(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }

    @GetMapping("/ready")
    public ResponseEntity<Map<String, String>> ready() {
        try {
            // runCommand așteaptă un Document (Bson), nu un Map Java
            mongoTemplate.getDb().runCommand(new Document("ping", 1));
            return ResponseEntity.ok(Map.of("status", "READY", "database", "connected"));
        } catch (Exception e) {
            return ResponseEntity.status(503)
                    .body(Map.of("status", "NOT_READY", "database", "disconnected"));
        }
    }
}