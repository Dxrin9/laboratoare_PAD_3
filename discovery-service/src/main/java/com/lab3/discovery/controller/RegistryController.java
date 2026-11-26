package com.lab3.discovery.controller;

import com.lab3.discovery.model.ServiceInstance;
import com.lab3.discovery.service.RegistryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/registry")
@RequiredArgsConstructor
public class RegistryController {

    private final RegistryService registryService;

    /** Înregistrare: POST /registry/register */
    @PostMapping("/register")
    public ResponseEntity<ServiceInstance> register(@RequestBody ServiceInstance instance) {
        if (instance.getServiceName() == null || instance.getInstanceId() == null || instance.getUrl() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(registryService.register(instance));
    }

    /** Heartbeat: POST /registry/heartbeat/{service}/{instance} */
    @PostMapping("/heartbeat/{serviceName}/{instanceId}")
    public ResponseEntity<Map<String, Object>> heartbeat(
            @PathVariable String serviceName,
            @PathVariable String instanceId) {
        boolean ok = registryService.heartbeat(serviceName, instanceId);
        if (!ok) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    /** Deregistrare: DELETE /registry/{service}/{instance} */
    @DeleteMapping("/{serviceName}/{instanceId}")
    public ResponseEntity<Void> deregister(
            @PathVariable String serviceName,
            @PathVariable String instanceId) {
        boolean removed = registryService.deregister(serviceName, instanceId);
        return removed ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    /** Instanțe sănătoase: GET /registry/services/{service} */
    @GetMapping("/services/{serviceName}")
    public ResponseEntity<List<ServiceInstance>> getServices(@PathVariable String serviceName) {
        return ResponseEntity.ok(registryService.getHealthyInstances(serviceName));
    }

    /** Toate instanțele (inclusiv DOWN): GET /registry/services/{service}/all */
    @GetMapping("/services/{serviceName}/all")
    public ResponseEntity<List<ServiceInstance>> getAllServices(@PathVariable String serviceName) {
        return ResponseEntity.ok(registryService.getAllInstances(serviceName));
    }
}