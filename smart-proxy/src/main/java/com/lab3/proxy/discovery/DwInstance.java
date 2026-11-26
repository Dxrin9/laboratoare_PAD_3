package com.lab3.proxy.discovery;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DwInstance {
    private String serviceName;
    private String instanceId;
    private String url;
    private String status;
    private String blocId;
    private String role;

    public boolean isHealthy() {
        return "UP".equals(status);
    }
}