package com.lab3.proxy.priority;

import com.lab3.proxy.forward.RequestForwarder;
import com.lab3.proxy.discovery.DwInstance;
import com.lab3.proxy.balancer.LoadBalancer;
import com.lab3.proxy.controller.ProxyController;
import com.lab3.proxy.discovery.ServiceDiscoveryClient;
import com.lab3.proxy.forward.ForwardingService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class RequestWorker {

    private final PriorityQueueService queueService;
    private final ServiceDiscoveryClient discoveryClient;
    private final LoadBalancer loadBalancer;
    private final RequestForwarder forwarder;
    private final ProxyController proxyController;
    private final ForwardingService forwardingService;

    /** Numărul de worker-i care procesează din coadă. */
    private static final int WORKER_COUNT = 20;  // mai mulți worker-i = coadă procesată mai rapid

    private ExecutorService executor;

    @PostConstruct
    public void start() {
        executor = Executors.newFixedThreadPool(WORKER_COUNT);
        for (int i = 0; i < WORKER_COUNT; i++) {
            executor.submit(this::workerLoop);
        }
        log.info("Started {} priority queue workers", WORKER_COUNT);
    }

    @PreDestroy
    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private void workerLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                PrioritizedRequest request = queueService.dequeue();
                process(request);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Worker error", e);
            }
        }
    }

    private void process(PrioritizedRequest request) {
        long start = System.currentTimeMillis();
        try {
            List<DwInstance> instances = discoveryClient.getHealthyInstances();
            if (instances.isEmpty()) {
                request.getResultFuture().complete(
                        ResponseEntity.status(503).body("No backend".getBytes()));
                return;
            }

            // Folosește forwardWithResilience din ProxyController (cu broadcast)
            ResponseEntity<byte[]> response = forwardingService.forwardWithResilience(
                    request.getMethod(), request.getPath(), request.getBody(),
                    request.getHeaders(), instances, true, request.getTargetBackendId());

            if (response == null) {
                request.getResultFuture().complete(
                        ResponseEntity.status(503).body("No response".getBytes()));
            } else {
                request.getResultFuture().complete(response);
            }

            log.debug("Processed {} [{}] {} {} -> {} (total: {}ms)",
                    request.getId(), request.getPriority(),
                    request.getMethod(), request.getPath(),
                    response != null ? response.getStatusCode() : "null",
                    System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.warn("Failed to process {}: {}", request.getId(), e.getMessage());
            request.getResultFuture().complete(
                    ResponseEntity.status(503).body(("Error: " + e.getMessage()).getBytes()));
        }
    }
}