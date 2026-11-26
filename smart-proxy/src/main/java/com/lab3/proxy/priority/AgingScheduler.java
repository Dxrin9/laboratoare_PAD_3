package com.lab3.proxy.priority;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgingScheduler {

    private final PriorityQueueService queueService;

    /** Rulează aging la fiecare 2 secunde, indiferent de starea worker-ilor. */
    @Scheduled(fixedRate = 2_000)
    public void applyAging() {
        queueService.applyAging();
    }
}