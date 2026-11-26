package com.lab3.dw.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.net.InetAddress;
import java.util.Map;
import java.util.HashMap;

@Slf4j
@Component
public class DiscoveryClient implements ApplicationRunner {

    @Value("${INSTANCE_ID:dw-unknown}")
    private String instanceId;

    @Value("${SERVER_PORT:8081}")
    private int port;

    @Value("${DISCOVERY_URL:http://discovery:8761}")
    private String discoveryUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public void run(ApplicationArguments args) {
        registerWithDiscovery();
    }

    private void registerWithDiscovery() {
        try {
            String selfUrl = "http://" + getHostname() + ":" + port;
            
            // Trimite BLOC_ID și ROLE la Discovery
            String blocId = System.getenv("BLOC_ID");
            String role = System.getenv("ROLE");
            
            Map<String, String> body = new HashMap<>();
            body.put("serviceName", "dw");
            body.put("instanceId", instanceId);
            body.put("url", selfUrl);
            if (blocId != null) body.put("blocId", blocId);
            if (role != null) body.put("role", role);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

            restTemplate.postForObject(discoveryUrl + "/registry/register", request, String.class);
            log.info("Registered with discovery: dw/{} at {} (bloc={}, role={})", 
                    instanceId, selfUrl, blocId, role);
        } catch (Exception e) {
            log.warn("Could not register with discovery: {}", e.getMessage());
        }
    }

    @Scheduled(fixedRate = 15_000)
    public void sendHeartbeat() {
        try {
            restTemplate.postForObject(
                    discoveryUrl + "/registry/heartbeat/dw/" + instanceId,
                    null, String.class);
        } catch (Exception e) {
            log.warn("Heartbeat failed, retrying registration: {}", e.getMessage());
            registerWithDiscovery();
        }
    }

    private String getHostname() {
        // În Kubernetes, hostname-ul pod-ului nu e rezolvabil DNS.
        // Folosim numele serviciului (dw) care face load balancing automat.
        String k8sServiceName = System.getenv("K8S_SERVICE_NAME");
        if (k8sServiceName != null && !k8sServiceName.isEmpty()) {
            return k8sServiceName;
        }
        // Fallback pentru Docker Compose
        return instanceId;
    }
}