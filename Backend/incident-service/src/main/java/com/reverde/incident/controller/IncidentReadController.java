package com.reverde.incident.controller;

import io.swagger.v3.oas.annotations.Parameter;
import com.reverde.incident.dto.IncidentSummary;
import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.service.DamageAssessmentService;
import com.reverde.incident.service.FireIncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
@Tag(name = "Incident integration", description = "Read-only contracts for other microservices.")
public class IncidentReadController {
    private final FireIncidentService incidents;
    private final DamageAssessmentService assessments;
    private final com.reverde.incident.service.IncidentContextService context;

    public IncidentReadController(FireIncidentService incidents, DamageAssessmentService assessments,
                                  com.reverde.incident.service.IncidentContextService context) {
        this.incidents = incidents;
        this.assessments = assessments;
        this.context = context;
    }

    private void requireReviewer() {
        if (!com.reverde.incident.security.Caller.current().canReview()) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
                    "Only an officer or another service can use the integration API.");
        }
    }

    @GetMapping("/{incidentId}")
    @Operation(summary = "Read incident identity, status and forest zone", description = "Does not call another service.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer, an admin or Recovery can use this API")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public IncidentSummary get(@Parameter(description = "Incident id", example = "25") @PathVariable Long incidentId) {
        requireReviewer();
        return IncidentSummary.from(incidents.getIncidentById(incidentId));
    }

    @GetMapping
    @Operation(summary = "List incident summaries", description = "Optional forestZoneId and status filters; no remote lookups.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "forestZoneId or status is invalid")
    @ApiResponse(responseCode = "403", description = "Only an officer, an admin or Recovery can use this API")
    public List<IncidentSummary> list(@Parameter(description = "Only this forest zone", example = "7") @RequestParam(required = false) Long forestZoneId,
                                      @Parameter(description = "Only this status", example = "REPORTED") @RequestParam(required = false) IncidentStatus status) {
        requireReviewer();
        return incidents.getIncidents(forestZoneId, status).stream().map(IncidentSummary::from).toList();
    }

    @GetMapping("/{incidentId}/damage-assessments")
    @Operation(summary = "Read an incident's damage assessments",
            description = "Does not call another service.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer, an admin or Recovery can use this API")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public List<com.reverde.incident.dto.DamageAssessmentSummary> assessments(@Parameter(description = "Incident id", example = "25") @PathVariable Long incidentId) {
        requireReviewer();
        return assessments.getAssessmentsByIncidentId(incidentId).stream()
                .map(com.reverde.incident.dto.DamageAssessmentSummary::from).toList();
    }

    @GetMapping("/{incidentId}/context")
    @Operation(summary = "Read incident context for Recovery", description = "Includes the current forest-zone name from Biodiversity and the fire date/coordinates from Incident. Calls Biodiversity; may return 404, 502 or 503. The basic summary endpoint remains local.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer, an admin or Recovery can use this API")
    @ApiResponse(responseCode = "404", description = "Incident or forest zone not found")
    @ApiResponse(responseCode = "502", description = "The forest service sent an unusable answer")
    @ApiResponse(responseCode = "503", description = "The forest service is unavailable")
    public com.reverde.incident.dto.IncidentContext context(@Parameter(description = "Incident id", example = "25") @PathVariable Long incidentId) {
        requireReviewer();
        return context.get(incidentId);
    }
}
