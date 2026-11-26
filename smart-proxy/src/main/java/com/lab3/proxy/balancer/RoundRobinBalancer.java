package com.lab3.proxy.balancer;

import com.lab3.proxy.discovery.DwInstance;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RoundRobinBalancer implements LoadBalancer {

    /**
     * AtomicInteger — thread-safe fără lock explicit.
     * getAndIncrement() e atomic → nu ai race conditions.
     */
    private final AtomicInteger counter = new AtomicInteger(0);

    @Override
    public DwInstance choose(List<DwInstance> instances) {
        if (instances == null || instances.isEmpty()) {
            throw new NoAvailableBackendException("No healthy DW instances available");
        }
        int index = Math.abs(counter.getAndIncrement() % instances.size());
        return instances.get(index);
    }

    public static class NoAvailableBackendException extends RuntimeException {
        public NoAvailableBackendException(String message) {
            super(message);
        }
    }
}