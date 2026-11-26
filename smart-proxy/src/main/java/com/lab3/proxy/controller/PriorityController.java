package com.lab3.proxy.controller;

import com.lab3.proxy.priority.Priority;
import com.lab3.proxy.priority.PriorityQueueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/priority")
@RequiredArgsConstructor
public class PriorityController {

    private final PriorityQueueService queueService;

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
                "high", queueService.getQueueSize(Priority.HIGH),
                "normal", queueService.getQueueSize(Priority.NORMAL),
                "low", queueService.getQueueSize(Priority.LOW),
                "enqueued", queueService.getEnqueuedCount(),
                "processed", queueService.getProcessedCount()
        ));
    }
}