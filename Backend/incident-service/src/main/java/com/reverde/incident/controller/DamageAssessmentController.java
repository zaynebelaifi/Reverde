package com.reverde.incident.controller;

import io.swagger.v3.oas.annotations.Parameter;
import com.reverde.incident.dto.DamageAssessmentRequest;
import com.reverde.incident.entity.DamageAssessment;
import com.reverde.incident.service.DamageAssessmentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/damage-assessments")
@Tag(name = "Damage Assessments",
        description = "Manage damage caused by forest fires")
public class DamageAssessmentController {

    private final DamageAssessmentService damageAssessmentService;
    private final com.reverde.incident.service.FireIncidentService incidents;
    private final com.reverde.incident.security.IncidentAccess access;

    public DamageAssessmentController(
            DamageAssessmentService damageAssessmentService,
            com.reverde.incident.service.FireIncidentService incidents,
            com.reverde.incident.security.IncidentAccess access) {

        this.damageAssessmentService = damageAssessmentService;
        this.incidents = incidents;
        this.access = access;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a damage assessment",
            description = "OFFICER or ADMIN. The incident must exist. An incident can have several assessments.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Incident not found")
    public DamageAssessment createAssessment(
            @Valid @RequestBody DamageAssessmentRequest request) {

        access.requireReviewer("record damage assessments");
        return damageAssessmentService.createAssessment(request);
    }

    @GetMapping
    @Operation(summary = "Retrieve all damage assessments",
            description = "A REPORTER only gets the assessments of their own reports.")
    public List<DamageAssessment> getAllAssessments() {

        return damageAssessmentService.getAllAssessments();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retrieve a damage assessment by ID",
            description = "A REPORTER can only open the assessments of their own reports (403).")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "A reporter can only open their own reports")
    @ApiResponse(responseCode = "404", description = "Damage assessment not found")
    public DamageAssessment getAssessmentById(
            @Parameter(description = "Assessment id", example = "1") @PathVariable Long id) {

        DamageAssessment assessment = damageAssessmentService.getAssessmentById(id);
        access.requireView(incidents.getIncidentById(assessment.getIncidentId()));
        return assessment;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a damage assessment",
            description = "OFFICER or ADMIN only.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Damage assessment or incident not found")
    public DamageAssessment updateAssessment(
            @Parameter(description = "Assessment id", example = "1") @PathVariable Long id,
            @Valid @RequestBody DamageAssessmentRequest request) {

        access.requireReviewer("change damage assessments");
        return damageAssessmentService.updateAssessment(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a damage assessment",
            description = "OFFICER or ADMIN only.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Damage assessment not found")
    public void deleteAssessment(@Parameter(description = "Assessment id", example = "1") @PathVariable Long id) {

        access.requireReviewer("delete damage assessments");
        damageAssessmentService.deleteAssessment(id);
    }
}