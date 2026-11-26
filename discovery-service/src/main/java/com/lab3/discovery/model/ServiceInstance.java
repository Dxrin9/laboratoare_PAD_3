package com.lab3.discovery.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceInstance {
    
    /** Numele serviciului: "dw", "proxy", etc. */
    private String serviceName;
    
    /** Identificator unic al instanței: "dw-1", "dw-2", etc. */
    private String instanceId;
    
    /** URL-ul complet: "http://dw-1:8081" */
    private String url;
    
    /** Când s-a înregistrat */
    private Instant registeredAt;
    
    /** Ultimul heartbeat primit */
    private Instant lastHeartbeat;
    
    /** Stare: UP / DOWN */
    private String status;

    private String blocId;
    private String role;
}