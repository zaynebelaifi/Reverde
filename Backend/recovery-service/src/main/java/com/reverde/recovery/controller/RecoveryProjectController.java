package com.reverde.recovery.controller;

import com.reverde.recovery.domain.PlantingRecord;
import com.reverde.recovery.domain.PlantingInspection;
import com.reverde.recovery.domain.ProjectStatus;
import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.domain.RecoveryProjectHistory;
import com.reverde.recovery.dto.CreatePlantingInspectionRequest;
import com.reverde.recovery.dto.CreatePlantingRecordRequest;
import com.reverde.recovery.dto.CreateRecoveryProjectRequest;
import com.reverde.recovery.dto.DamageAssessmentResponse;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.dto.RepairIncidentReferenceRequest;
import com.reverde.recovery.dto.PlantingSurvivalSummary;
import com.reverde.recovery.dto.UpdatePlantingRecordRequest;
import com.reverde.recovery.dto.UpdateRecoveryProjectRequest;
import com.reverde.recovery.dto.UpdateProjectStatusRequest;
import com.reverde.recovery.service.RecoveryProjectService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
public class RecoveryProjectController {
    private final RecoveryProjectService service;

    public RecoveryProjectController(RecoveryProjectService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(tags = {"Recovery projects"}, summary = "Create a recovery project", description = "Calls incident-service via a load-balanced REST client or the configured direct URL. Requires a VERIFIED incident and matching forestZoneId. Returns 404 for an unknown incident, 409 for an ineligible incident or zone mismatch, 503 if Incident is unavailable; no project is saved on failure.")
    public RecoveryProject createProject(@RequestBody CreateRecoveryProjectRequest request,
                                         @AuthenticationPrincipal Jwt principal) {
        return service.createProject(request, principal.getSubject());
    }

    @GetMapping
    @Operation(tags = {"Recovery projects"}, summary = "List recovery projects")
    public List<RecoveryProject> findAllProjects() {
        return service.findAllProjects();
    }

    @GetMapping("/search")
    @Operation(tags = {"Recovery projects"}, summary = "Search recovery projects with filters and pagination")
    public PageResult<RecoveryProject> searchProjects(
        @RequestParam(required = false) ProjectStatus status,
        @RequestParam(required = false) String incidentId,
        @RequestParam(required = false) String forestZoneId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) LocalDate plannedStartFrom,
        @RequestParam(required = false) LocalDate plannedStartTo,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "createdAt") String sortBy,
        @RequestParam(defaultValue = "asc") String direction
    ) {
        return service.searchProjects(status, incidentId, forestZoneId, name,
            plannedStartFrom, plannedStartTo, page, size, sortBy, direction);
    }

    @GetMapping("/{projectId}")
    @Operation(tags = {"Recovery projects"}, summary = "Get a recovery project")
    public RecoveryProject findProject(@PathVariable UUID projectId) {
        return service.findProject(projectId);
    }

    @PutMapping("/{projectId}")
    @Operation(tags = {"Recovery projects"}, summary = "Update editable recovery project details")
    public RecoveryProject updateProject(@PathVariable UUID projectId,
                                         @RequestBody UpdateRecoveryProjectRequest request,
                                         @AuthenticationPrincipal Jwt principal) {
        return service.updateProject(projectId, request, principal.getSubject());
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(tags = {"Recovery projects"}, summary = "Delete a recovery project and its planting data")
    public void deleteProject(@PathVariable UUID projectId,
                              @AuthenticationPrincipal Jwt principal) {
        service.deleteProject(projectId, principal.getSubject());
    }

    @GetMapping("/{projectId}/history")
    @Operation(tags = {"Project history"}, summary = "Read a project's append-only change history")
    public List<RecoveryProjectHistory> projectHistory(@PathVariable UUID projectId) {
        return service.findProjectHistory(projectId);
    }

    @PatchMapping("/{projectId}/incident-reference")
    @Operation(tags = {"Incident integration"}, summary = "Repair malformed legacy incident references",
        description = "Only projects with nonnumeric references can be repaired. The replacement must be a verified incident with its matching forest zone.")
    public RecoveryProject repairIncidentReference(@PathVariable UUID projectId,
        @RequestBody RepairIncidentReferenceRequest request,
        @AuthenticationPrincipal Jwt principal) {
        return service.repairIncidentReference(projectId, request, principal.getSubject());
    }

    @GetMapping("/{projectId}/incident-assessments")
    @Operation(tags = {"Incident integration"}, summary = "Get the damage assessments for this project's fire incident")
    public List<DamageAssessmentResponse> findIncidentAssessments(@PathVariable UUID projectId) {
        return service.findIncidentAssessments(projectId);
    }

    @PatchMapping("/{projectId}/status")
    @Operation(tags = {"Recovery projects"}, summary = "Update a recovery project's status")
    public RecoveryProject updateStatus(
        @PathVariable UUID projectId,
        @RequestBody UpdateProjectStatusRequest request,
        @AuthenticationPrincipal Jwt principal
    ) {
        return service.updateStatus(projectId, request.status(), request.reason(), principal.getSubject());
    }

    @PostMapping("/{projectId}/plantings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(tags = {"Planting records"}, summary = "Add a planting record to a recovery project")
    public PlantingRecord addPlanting(
        @PathVariable UUID projectId,
        @RequestBody CreatePlantingRecordRequest request
    ) {
        return service.addPlanting(projectId, request);
    }

    @GetMapping("/{projectId}/plantings")
    @Operation(tags = {"Planting records"}, summary = "List a recovery project's planting records")
    public List<PlantingRecord> findPlantings(@PathVariable UUID projectId) {
        return service.findPlantings(projectId);
    }

    @GetMapping("/{projectId}/plantings/search")
    @Operation(tags = {"Planting records"}, summary = "Search planting records with filters and pagination")
    public PageResult<PlantingRecord> searchPlantings(
        @PathVariable UUID projectId,
        @RequestParam(required = false) String speciesId,
        @RequestParam(required = false) LocalDate plantedFrom,
        @RequestParam(required = false) LocalDate plantedTo,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "plantedOn") String sortBy,
        @RequestParam(defaultValue = "asc") String direction
    ) {
        return service.searchPlantings(projectId, speciesId, plantedFrom, plantedTo,
            page, size, sortBy, direction);
    }

    @GetMapping("/{projectId}/plantings/{plantingId}")
    @Operation(tags = {"Planting records"}, summary = "Get one planting record")
    public PlantingRecord findPlanting(@PathVariable UUID projectId, @PathVariable UUID plantingId) {
        return service.findPlanting(projectId, plantingId);
    }

    @PutMapping("/{projectId}/plantings/{plantingId}")
    @Operation(tags = {"Planting records"}, summary = "Update a planting record")
    public PlantingRecord updatePlanting(@PathVariable UUID projectId, @PathVariable UUID plantingId,
                                         @RequestBody UpdatePlantingRecordRequest request) {
        return service.updatePlanting(projectId, plantingId, request);
    }

    @DeleteMapping("/{projectId}/plantings/{plantingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(tags = {"Planting records"}, summary = "Delete a planting record without inspection history")
    public void deletePlanting(@PathVariable UUID projectId, @PathVariable UUID plantingId) {
        service.deletePlanting(projectId, plantingId);
    }

    @PostMapping("/{projectId}/plantings/{plantingId}/inspections")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(tags = {"Planting inspections"}, summary = "Record an immutable follow-up inspection")
    public PlantingInspection addInspection(@PathVariable UUID projectId, @PathVariable UUID plantingId,
                                            @RequestBody CreatePlantingInspectionRequest request,
                                            @AuthenticationPrincipal Jwt principal) {
        return service.addInspection(projectId, plantingId, request, principal.getSubject());
    }

    @GetMapping("/{projectId}/plantings/{plantingId}/inspections")
    @Operation(tags = {"Planting inspections"}, summary = "List follow-up inspections for a planting record")
    public List<PlantingInspection> findInspections(@PathVariable UUID projectId, @PathVariable UUID plantingId) {
        return service.findInspections(projectId, plantingId);
    }

    @GetMapping("/{projectId}/planting-survival")
    @Operation(tags = {"Planting inspections"}, summary = "Summarize survival using each planting record's latest inspection")
    public PlantingSurvivalSummary plantingSurvival(@PathVariable UUID projectId) {
        return service.plantingSurvival(projectId);
    }

    @GetMapping("/{projectId}/damage-assessments")
    @Operation(tags = {"Incident integration"}, summary = "Read the project's incident damage assessments", description = "Read-only call to incident-service. An empty list means no assessment has been recorded.")
    public List<com.reverde.recovery.client.DamageAssessmentResponse> findDamageAssessments(@PathVariable UUID projectId) {
        return service.findDamageAssessments(projectId);
    }

    @GetMapping("/{projectId}/incident-context")
    @Operation(tags = {"Incident integration"}, summary = "Read the project's incident and forest-zone name", description = "Recovery calls Incident, which resolves the live zone name from Biodiversity. Coordinates describe the fire. Local project reads remain independent of this optional lookup.")
    public com.reverde.recovery.client.IncidentContext findIncidentContext(@PathVariable UUID projectId) {
        return service.findIncidentContext(projectId);
    }
}
