package com.reverde.recovery.controller;

import com.reverde.recovery.domain.PlantingRecord;
import com.reverde.recovery.domain.ProjectStatus;
import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.dto.CreatePlantingRecordRequest;
import com.reverde.recovery.dto.CreateRecoveryProjectRequest;
import com.reverde.recovery.dto.DamageAssessmentResponse;
import com.reverde.recovery.dto.UpdateProjectStatusRequest;
import com.reverde.recovery.service.RecoveryProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
@Tag(name = "Recovery projects", description = "Create and track post-fire restoration projects and planting records.")
public class RecoveryProjectController {
    private final RecoveryProjectService service;

    public RecoveryProjectController(RecoveryProjectService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a recovery project", description = "Calls incident-service via OpenFeign/Eureka. Requires a VERIFIED incident and matching forestZoneId. Returns 404 for an unknown incident, 409 for an ineligible incident or zone mismatch, 503 if Incident is unavailable; no project is saved on failure.")
    public RecoveryProject createProject(@RequestBody CreateRecoveryProjectRequest request) {
        return service.createProject(request);
    }

    @GetMapping
    @Operation(summary = "List recovery projects")
    public List<RecoveryProject> findAllProjects() {
        return service.findAllProjects();
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get a recovery project")
    public RecoveryProject findProject(@PathVariable UUID projectId) {
        return service.findProject(projectId);
    }

    @GetMapping("/{projectId}/incident-assessments")
    @Operation(summary = "Get the damage assessments for this project's fire incident")
    public List<DamageAssessmentResponse> findIncidentAssessments(@PathVariable UUID projectId) {
        return service.findIncidentAssessments(projectId);
    }

    @PatchMapping("/{projectId}/status")
    @Operation(summary = "Update a recovery project's status")
    public RecoveryProject updateStatus(
        @PathVariable UUID projectId,
        @RequestBody UpdateProjectStatusRequest request
    ) {
        return service.updateStatus(projectId, request.status());
    }

    @PostMapping("/{projectId}/plantings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a planting record to a recovery project")
    public PlantingRecord addPlanting(
        @PathVariable UUID projectId,
        @RequestBody CreatePlantingRecordRequest request
    ) {
        return service.addPlanting(projectId, request);
    }

    @GetMapping("/{projectId}/plantings")
    @Operation(summary = "List a recovery project's planting records")
    public List<PlantingRecord> findPlantings(@PathVariable UUID projectId) {
        return service.findPlantings(projectId);
    }

    @GetMapping("/{projectId}/damage-assessments")
    @Operation(summary = "Read the project's incident damage assessments", description = "Read-only call to incident-service. An empty list means no assessment has been recorded.")
    public List<com.reverde.recovery.client.DamageAssessmentResponse> findDamageAssessments(@PathVariable UUID projectId) {
        return service.findDamageAssessments(projectId);
    }

    @GetMapping("/{projectId}/incident-context")
    @Operation(summary = "Read the project's incident and forest-zone name", description = "Recovery calls Incident, which resolves the live zone name from Biodiversity. Coordinates describe the fire. Local project reads remain independent of this optional lookup.")
    public com.reverde.recovery.client.IncidentContext findIncidentContext(@PathVariable UUID projectId) {
        return service.findIncidentContext(projectId);
    }
}
