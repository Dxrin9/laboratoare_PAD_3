package com.lab3.proxy.priority;

import lombok.Data;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Data
public class PrioritizedRequest {
    private final String id;
    private Priority priority;              // ← nu mai e final (aging îl modifică)
    private String targetBackendId;
    private final long enqueuedAt;
    private final String method;
    private final String path;
    private final byte[] body;
    private final org.springframework.http.HttpHeaders headers;
    private final CompletableFuture<org.springframework.http.ResponseEntity<byte[]>> resultFuture;

    public PrioritizedRequest(String method, String path, byte[] body,
                              org.springframework.http.HttpHeaders headers, Priority priority) {
        this.id = UUID.randomUUID().toString();
        this.priority = priority;
        this.enqueuedAt = System.currentTimeMillis();
        this.method = method;
        this.path = path;
        this.body = body;
        this.headers = headers;
        this.resultFuture = new CompletableFuture<>();
    }

    public long getWaitTime() {
        return System.currentTimeMillis() - enqueuedAt;
    }
}