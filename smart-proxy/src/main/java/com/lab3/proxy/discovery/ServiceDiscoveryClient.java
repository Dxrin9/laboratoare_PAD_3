package com.lab3.proxy.discovery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class ServiceDiscoveryClient {

    @Value("${DISCOVERY_URL:http://discovery:8761}")
    private String discoveryUrl;

    @Value("${SERVICE_NAME:dw}")
    private String serviceName;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * CopyOnWriteArrayList — thread-safe pentru citiri dese + scrieri rare.
     * Lista e citită la fiecare request (prin load balancer) → trebuie rapidă.
     * Se actualizează periodic de @Scheduled.
     */
    private final List<DwInstance> cachedInstances = new CopyOnWriteArrayList<>();

    /** Reîmprospătează lista de instanțe la fiecare 5 secunde. */
    @Scheduled(fixedRate = 5_000)
    public void refreshInstances() {
        try {
            String url = discoveryUrl + "/registry/services/" + serviceName;
            DwInstance[] instances = restTemplate.getForObject(url, DwInstance[].class);
            if (instances == null) instances = new DwInstance[0];
            
            cachedInstances.clear();
            cachedInstances.addAll(List.of(instances));
            
            log.debug("Refreshed {} DW instances", cachedInstances.size());
        } catch (Exception e) {
            log.warn("Failed to refresh instances from discovery: {}", e.getMessage());
        }
    }

    /** Returnează lista curentă de instanțe sănătoase (din cache). */
    public List<DwInstance> getHealthyInstances() {
        return List.copyOf(cachedInstances);
    }

    /** Forțează refresh (util după un eșec de forward). */
    public void invalidate() {
        refreshInstances();
    }
}