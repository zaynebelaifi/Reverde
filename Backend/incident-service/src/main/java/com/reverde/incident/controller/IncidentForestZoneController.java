package com.reverde.incident.controller;

import com.reverde.incident.client.ForestZoneResponse;
import com.reverde.incident.service.ForestZoneLookup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/forest-zones")
@Tag(name = "Incident forest zones", description = "Forest-zone choices fetched from Biodiversity through OpenFeign.")
public class IncidentForestZoneController {
    private final ForestZoneLookup forests;

    public IncidentForestZoneController(ForestZoneLookup forests) { this.forests = forests; }

    @GetMapping
    @Operation(summary = "List named forest zones for reporting", description = "Live Biodiversity data, sorted by name. Empty zones: []; unavailable provider: 503. No local forest catalogue is created.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "502", description = "The forest service sent an unusable answer")
    @ApiResponse(responseCode = "503", description = "The forest service is unavailable")
    public List<ForestZoneResponse> list() { return forests.listZones(); }
}
