package com.reverde.forestbiodiversity.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "incident-service", configuration = IncidentClientConfig.class)
public interface IncidentClient {
    @GetMapping("/api/incidents/{incidentId}")
    IncidentSummary getIncident(@PathVariable("incidentId") Long incidentId);

    @GetMapping("/api/incidents")
    List<IncidentSummary> getIncidents(@RequestParam("forestZoneId") Long forestZoneId,
                                     @RequestParam(value = "status", required = false) String status);
}
