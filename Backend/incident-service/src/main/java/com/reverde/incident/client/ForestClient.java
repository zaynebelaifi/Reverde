package com.reverde.incident.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Forest owns zones; Eureka and LoadBalancer resolve this service name. */
@FeignClient(name = "forest-biodiversity-service")
public interface ForestClient {
    @GetMapping("/api/forest-zones")
    java.util.List<ForestZoneResponse> getZones();

    @GetMapping("/api/forest-zones/{id}")
    ForestZoneResponse getZone(@PathVariable("id") Long id);
}
