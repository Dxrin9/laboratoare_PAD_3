package com.lab3.dw.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab3.dw.model.ChangelogEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class WebhookNotifier {

    /** Map: webhookUrl → abonat activ. */
    private final Map<String, Boolean> subscribers = new ConcurrentHashMap<>();

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void subscribe(String webhookUrl) {
        subscribers.put(webhookUrl, true);
        log.info("Webhook subscribed: {}", webhookUrl);
    }

    public void unsubscribe(String webhookUrl) {
        subscribers.remove(webhookUrl);
        log.info("Webhook unsubscribed: {}", webhookUrl);
    }

    public int getSubscriberCount() {
        return subscribers.size();
    }

    /**
     * Notifică toți abonații despre o modificare.
     * Rulează asincron (nu blochează request-ul principal).
     */
    @Async
    public void notifyAll(ChangelogEntry entry) {
        if (subscribers.isEmpty()) return;

        Map<String, Object> event = Map.of(
                "event", "entity.changed",
                "entityType", entry.getEntityType(),
                "entityId", entry.getEntityId(),
                "operation", entry.getOperation().name(),
                "timestamp", entry.getTimestamp().toString()
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(event, headers);

        subscribers.keySet().forEach(url -> {
            try {
                restTemplate.postForObject(url, request, String.class);
                log.debug("Webhook sent to {}: {} {} {}", url, entry.getOperation(),
                        entry.getEntityType(), entry.getEntityId());
            } catch (Exception e) {
                log.warn("Webhook to {} failed: {}", url, e.getMessage());
            }
        });
    }
}