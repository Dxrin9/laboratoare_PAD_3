package com.lab3.dw.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lab3.dw.model.ChangelogEntry;
import com.lab3.dw.repository.ChangelogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChangelogService {

    private final ChangelogRepository changelogRepository;
    private final WebhookNotifier webhookNotifier;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public void record(String entityType, String entityId,
                       ChangelogEntry.Operation operation, Object data) {
        try {
            String dataJson = data == null ? null : objectMapper.writeValueAsString(data);
            ChangelogEntry entry = ChangelogEntry.builder()
                    .entityType(entityType)
                    .entityId(entityId)
                    .operation(operation)
                    .timestamp(Instant.now())
                    .data(dataJson)
                    .build();
            ChangelogEntry saved = changelogRepository.save(entry);
            log.info("Changelog saved: {} {} {} (id={})", operation, entityType, entityId, saved.getId());
            webhookNotifier.notifyAll(saved);
        } catch (Exception e) {
            log.error("Failed to record changelog", e);
        }
    }

    public List<ChangelogEntry> getUpdates(Instant since) {
        return changelogRepository.findByTimestampAfterOrderByTimestampAsc(since);
    }

    public List<ChangelogEntry> getUpdatesByType(String entityType, Instant since) {
        return changelogRepository.findByEntityTypeAndTimestampAfterOrderByTimestampAsc(entityType, since);
    }
}