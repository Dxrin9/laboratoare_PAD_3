package com.lab3.discovery.service;

import com.lab3.discovery.model.ServiceInstance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RegistryService {

    /**
     * Structura: serviceName -> (instanceId -> ServiceInstance)
     * ConcurrentHashMap este thread-safe by design.
     * Outer map: "dw" -> { "dw-1": instance1, "dw-2": instance2 }
     */
    private final Map<String, Map<String, ServiceInstance>> registry = new ConcurrentHashMap<>();

    /** O instanță e considerată moartă dacă nu a dat heartbeat de X secunde. */
    private static final long HEARTBEAT_TIMEOUT_SECONDS = 30;

    public ServiceInstance register(ServiceInstance instance) {
        instance.setRegisteredAt(Instant.now());
        instance.setLastHeartbeat(Instant.now());
        instance.setStatus("UP");

        registry.computeIfAbsent(instance.getServiceName(), k -> new ConcurrentHashMap<>())
                .put(instance.getInstanceId(), instance);

        log.info("Registered: {}/{} at {}", 
                instance.getServiceName(), instance.getInstanceId(), instance.getUrl());
        return instance;
    }

    public boolean heartbeat(String serviceName, String instanceId) {
        Map<String, ServiceInstance> instances = registry.get(serviceName);
        if (instances == null) return false;
        
        ServiceInstance instance = instances.get(instanceId);
        if (instance == null) return false;
        
        instance.setLastHeartbeat(Instant.now());
        instance.setStatus("UP");
        return true;
    }

    public boolean deregister(String serviceName, String instanceId) {
        Map<String, ServiceInstance> instances = registry.get(serviceName);
        if (instances == null) return false;
        
        ServiceInstance removed = instances.remove(instanceId);
        if (removed != null) {
            log.info("Deregistered: {}/{}", serviceName, instanceId);
            return true;
        }
        return false;
    }

    public List<ServiceInstance> getHealthyInstances(String serviceName) {
        Map<String, ServiceInstance> instances = registry.get(serviceName);
        if (instances == null) return List.of();
        
        return instances.values().stream()
                .filter(i -> "UP".equals(i.getStatus()))
                .collect(Collectors.toList());
    }

    public List<ServiceInstance> getAllInstances(String serviceName) {
        Map<String, ServiceInstance> instances = registry.get(serviceName);
        return instances == null ? List.of() : List.copyOf(instances.values());
    }

    /**
     * Curăță instanțele moarte (fără heartbeat de HEARTBEAT_TIMEOUT_SECONDS).
     * Rulează la fiecare 10 secunde.
     */
    @Scheduled(fixedRate = 10_000)
    public void cleanupStaleInstances() {
        Instant threshold = Instant.now().minus(HEARTBEAT_TIMEOUT_SECONDS, ChronoUnit.SECONDS);
        
        registry.forEach((serviceName, instances) -> {
            instances.entrySet().removeIf(entry -> {
                ServiceInstance instance = entry.getValue();
                if (instance.getLastHeartbeat().isBefore(threshold)) {
                    log.warn("Removing stale instance: {}/{} (last heartbeat: {})",
                            serviceName, entry.getKey(), instance.getLastHeartbeat());
                    return true;
                }
                return false;
            });
        });
    }
}