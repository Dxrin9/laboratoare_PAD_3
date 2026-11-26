package com.lab3.proxy.balancer;

import com.lab3.proxy.discovery.DwInstance;
import java.util.List;

public interface LoadBalancer {
    /**
     * Alege o instanță din lista dată.
     * Aruncă excepție dacă lista e goală.
     */
    DwInstance choose(List<DwInstance> instances);
}