
package com.reverde.incident.controller;

import io.swagger.v3.oas.annotations.Parameter;
import com.reverde.incident.dto.FireIncidentRequest;
import com.reverde.incident.dto.IncidentStatusRequest;
import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.entity.DamageAssessment;
import com.reverde.incident.service.FireIncidentService;
import com.reverde.incident.service.DamageAssessmentService;
import com.reverde.incident.service.IncidentHistory;
import com.reverde.incident.entity.IncidentEvent;
import com.reverde.incident.entity.IncidentEventType;
import com.reverde.incident.dto.FireRiskContext;
import com.reverde.incident.service.FireRiskLookup;
import com.reverde.incident.security.Caller;
import com.reverde.incident.security.IncidentAccess;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/fire-incidents")
@Tag(name = "Fire Incidents",
        description = "Manage reported forest fire incidents")
public class FireIncidentController {

    private final FireIncidentService fireIncidentService;
    private final DamageAssessmentService damageAssessmentService;
    private final IncidentAccess access;
    private final IncidentHistory history;
    private final FireRiskLookup fireRisk;

    public FireIncidentController(
            FireIncidentService fireIncidentService,
            DamageAssessmentService damageAssessmentService,
            IncidentAccess access,
            IncidentHistory history,
            FireRiskLookup fireRisk) {

        this.fireIncidentService = fireIncidentService;
        this.damageAssessmentService = damageAssessmentService;
        this.access = access;
        this.history = history;
        this.fireRisk = fireRisk;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Report a new fire incident", description = "Any logged-in user. The reporter is recorded (reportedBy, reporterName). Validates forestZoneId with forest-biodiversity-service through OpenFeign/Eureka before saving. Unknown zone: 404; dependency unavailable: 503. New incidents start as REPORTED.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Forest zone not found")
    @ApiResponse(responseCode = "502", description = "The forest service sent an unusable answer")
    @ApiResponse(responseCode = "503", description = "The forest service is unavailable")
    public FireIncident createIncident(
            @Valid @RequestBody FireIncidentRequest request) {

        return fireIncidentService.createIncident(request);
    }

    @GetMapping
    @Operation(summary = "List fire incidents", description = "Optionally filter by forestZoneId and status. A REPORTER only gets their own reports.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "forestZoneId or status is invalid")
    public List<FireIncident> getAllIncidents(@Parameter(description = "Only this forest zone", example = "7") @RequestParam(required = false) Long forestZoneId,
                                             @Parameter(description = "Only this status", example = "REPORTED") @RequestParam(required = false) IncidentStatus status) {

        return fireIncidentService.getIncidents(forestZoneId, status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retrieve a fire incident by ID", description = "A REPORTER can only open their own reports (403).")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "A reporter can only open their own reports")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public FireIncident getIncidentById(
            @Parameter(description = "Incident id", example = "25") @PathVariable Long id) {

        return access.requireView(fireIncidentService.getIncidentById(id));
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "History of a fire incident", description = "Who reported, edited, verified or closed it, added photos or assessments, and when; oldest first. Same access as the incident itself: a REPORTER only for their own reports (403). Incidents reported before the history existed start with their first later change.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "A reporter can only open their own reports")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public List<IncidentEvent> getHistory(@Parameter(description = "Incident id", example = "25") @PathVariable Long id) {

        access.requireView(fireIncidentService.getIncidentById(id));
        List<IncidentEvent> events = history.of(id);
        return Caller.current().isReporter()
                ? events.stream().filter(e -> e.getType() != IncidentEventType.FIRE_RISK_AT_REPORT).toList()
                : events;
    }

    @GetMapping("/{id}/fire-risk")
    @Operation(summary = "Fire risk of the incident's forest zone", description = "OFFICER or ADMIN. Newest assessment from fire-risk-service (GET /risk-assessments/latest), judged against the fire date: AVAILABLE, STALE (assessed more than 3 days before the fire), NO_ASSESSMENT or UNAVAILABLE. Always 200: Fire Risk being down never blocks incident work.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public FireRiskContext getFireRisk(@Parameter(description = "Incident id", example = "25") @PathVariable Long id) {

        access.requireReviewer("see the fire risk");
        FireIncident incident = fireIncidentService.getIncidentById(id);
        return fireRisk.forZone(incident.getForestZoneId(), incident.getFireDate());
    }

    @GetMapping("/fire-risk")
    @Operation(summary = "Current fire risk of several forest zones", description = "OFFICER or ADMIN. For the incident list: one entry per zone (at most 100), judged against today. Cached a few minutes per zone.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "More than 100 forest zones")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    public List<FireRiskContext> getZoneRisks(@Parameter(description = "Forest zone ids, separated by commas", example = "5,7") @RequestParam List<Long> forestZoneIds) {

        access.requireReviewer("see the fire risk");
        List<Long> zones = forestZoneIds.stream().filter(z -> z != null && z > 0).distinct().toList();
        if (zones.size() > 100) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "At most 100 forest zones at a time.");
        }
        return zones.stream().map(zone -> fireRisk.forZone(zone, null)).toList();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a fire incident", description = "Officers; a REPORTER only their own report while it is REPORTED. A changed forestZoneId is validated with forest-biodiversity-service before saving; unchanged zones do not trigger a remote call.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Not your report, or an officer already verified it")
    @ApiResponse(responseCode = "404", description = "Incident or forest zone not found")
    @ApiResponse(responseCode = "409", description = "The forest zone is locked once the incident is verified")
    @ApiResponse(responseCode = "502", description = "The forest service sent an unusable answer")
    @ApiResponse(responseCode = "503", description = "The forest service is unavailable")
    public FireIncident updateIncident(
            @Parameter(description = "Incident id", example = "25") @PathVariable Long id,
            @Valid @RequestBody FireIncidentRequest request) {

        access.requireEdit(fireIncidentService.getIncidentById(id));
        return fireIncidentService.updateIncident(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a fire incident", description = "OFFICER or ADMIN only.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    @ApiResponse(responseCode = "409", description = "The incident still has damage assessments")
    public void deleteIncident(@Parameter(description = "Incident id", example = "25") @PathVariable Long id) {

        access.requireReviewer("delete an incident");
        fireIncidentService.deleteIncident(id);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update fire incident status", description = "OFFICER or ADMIN only.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    @ApiResponse(responseCode = "409", description = "Status change not allowed: only REPORTED to VERIFIED to CLOSED")
    public FireIncident updateStatus(
            @Parameter(description = "Incident id", example = "25") @PathVariable Long id,
            @Valid @RequestBody IncidentStatusRequest request) {

        access.requireReviewer("verify or close an incident");
        return fireIncidentService.updateStatus(
                id, request.status()
        );
    }
}
