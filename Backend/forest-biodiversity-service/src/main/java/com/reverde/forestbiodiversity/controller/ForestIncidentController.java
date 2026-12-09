package com.reverde.forestbiodiversity.controller;

import com.reverde.forestbiodiversity.client.IncidentSummary;
import com.reverde.forestbiodiversity.service.ForestIncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/forest-zones/{zoneId}/incidents")
@Tag(name = "Forest incident history", description = "Synchronous incident lookups using OpenFeign and Eureka.")
public class ForestIncidentController {
    private final ForestIncidentService service;

    public ForestIncidentController(ForestIncidentService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List a forest zone's incidents", description = "Optional status filter. Calls incident-service; returns 503 if unavailable.")
    public List<IncidentSummary> list(@PathVariable Long zoneId, @RequestParam(required = false) String status) {
        return service.list(zoneId, status);
    }

    @GetMapping("/{incidentId}")
    @Operation(summary = "Read an incident belonging to this forest zone")
    public IncidentSummary get(@PathVariable Long zoneId, @PathVariable Long incidentId) {
        return service.get(zoneId, incidentId);
    }
}
