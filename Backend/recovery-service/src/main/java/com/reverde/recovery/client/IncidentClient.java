package com.reverde.recovery.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "incident-service", url = "${reverde.incident.direct-url:}")
public interface IncidentClient {
    @GetMapping("/api/incidents/{incidentId}/context")
    IncidentContext getContext(@PathVariable("incidentId") Long incidentId);

    @GetMapping("/api/incidents/{incidentId}")
    IncidentSummary getIncident(@PathVariable("incidentId") Long incidentId);

    @GetMapping("/api/incidents/{incidentId}/damage-assessments")
    List<DamageAssessmentResponse> getDamageAssessments(@PathVariable("incidentId") Long incidentId);
}
