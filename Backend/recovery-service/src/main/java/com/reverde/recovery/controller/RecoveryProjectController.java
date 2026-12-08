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
    @Operation(summary = "Create a recovery project")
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
}
