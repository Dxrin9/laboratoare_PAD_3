package com.lab3.proxy.priority;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class PriorityQueueService {

    private final BlockingQueue<PrioritizedRequest> highQueue = new LinkedBlockingQueue<>();
    private final BlockingQueue<PrioritizedRequest> normalQueue = new LinkedBlockingQueue<>();
    private final BlockingQueue<PrioritizedRequest> lowQueue = new LinkedBlockingQueue<>();

    private static final long AGING_LOW_TO_NORMAL_MS = 5_000;
    private static final long AGING_NORMAL_TO_HIGH_MS = 10_000;

    private final AtomicLong enqueuedCount = new AtomicLong(0);
    private final AtomicLong processedCount = new AtomicLong(0);

    public synchronized void enqueue(PrioritizedRequest request) {
        switch (request.getPriority()) {
            case HIGH -> highQueue.offer(request);
            case NORMAL -> normalQueue.offer(request);
            case LOW -> lowQueue.offer(request);
        }
        enqueuedCount.incrementAndGet();
        notify();
        log.debug("Enqueued {} [{}] {} {}", request.getId(), request.getPriority(),
                request.getMethod(), request.getPath());
    }

    /**
     * Așteaptă cât timp toate cozile sunt goale, apoi alege HIGH → NORMAL → LOW.
     */
    public synchronized PrioritizedRequest dequeue() throws InterruptedException {
        while (highQueue.isEmpty() && normalQueue.isEmpty() && lowQueue.isEmpty()) {
            wait();
        }

        log.debug("dequeue: high={}, normal={}, low={}",
                highQueue.size(), normalQueue.size(), lowQueue.size());
        PrioritizedRequest req = highQueue.poll();
        if (req == null) {
            req = normalQueue.poll();
        }
        if (req == null) {
            req = lowQueue.remove();
        }

        processedCount.incrementAndGet();
        return req;
    }

    /**
     * Aging: rulează pe thread separat (vezi AgingScheduler).
     * Mută request-urile vechi în cozi superioare.
     */
    public synchronized void applyAging() {
        // LOW → NORMAL
        List<PrioritizedRequest> agedLow = new ArrayList<>();
        lowQueue.drainTo(agedLow);
        for (PrioritizedRequest req : agedLow) {
            if (req.getWaitTime() >= AGING_LOW_TO_NORMAL_MS) {
                req.setPriority(Priority.NORMAL);
                normalQueue.offer(req);
                log.info("Aging: {} LOW → NORMAL (waited {}ms)", req.getId(), req.getWaitTime());
            } else {
                lowQueue.offer(req);  // pune înapoi
            }
        }

        // NORMAL → HIGH
        List<PrioritizedRequest> agedNormal = new ArrayList<>();
        normalQueue.drainTo(agedNormal);
        for (PrioritizedRequest req : agedNormal) {
            if (req.getWaitTime() >= AGING_NORMAL_TO_HIGH_MS) {
                req.setPriority(Priority.HIGH);
                highQueue.offer(req);
                log.info("Aging: {} NORMAL → HIGH (waited {}ms)", req.getId(), req.getWaitTime());
            } else {
                normalQueue.offer(req);
            }
        }
    }

    public int getQueueSize(Priority priority) {
        return switch (priority) {
            case HIGH -> highQueue.size();
            case NORMAL -> normalQueue.size();
            case LOW -> lowQueue.size();
        };
    }

    public long getEnqueuedCount() { return enqueuedCount.get(); }
    public long getProcessedCount() { return processedCount.get(); }
}