package com.lab3.sync;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Map;

@Slf4j
@Component
public class PullScheduler {

    @Value("${DW_URL:http://dw-1:8081}")
    private String dwUrl;

    private final RestTemplate restTemplate = new RestTemplate();
    
    /** Ultima sincronizare (persistat în memorie pentru laborator). */
    private Instant lastSync = Instant.EPOCH;

    @Scheduled(fixedRate = 10_000)  // la fiecare 10s
    public void pull() {
        try {
            String url = dwUrl + "/sync/updates?since=" + lastSync;
            Map response = restTemplate.getForObject(url, Map.class);
            if (response == null) return;

            Integer count = (Integer) response.get("count");
            if (count != null && count > 0) {
                log.info("PULL: {} updates since {}", count, lastSync);
                // Aici ai procesa modificările (aplica local, notifica clienți, etc.)
                // Pentru laborator, doar loghează
            }

            String now = (String) response.get("now");
            if (now != null) {
                lastSync = Instant.parse(now);
            }
        } catch (Exception e) {
            log.warn("Pull failed from {}: {}", dwUrl, e.getMessage());
        }
    }
}