package com.reverde.incident.controller;

import com.reverde.incident.dto.DamageAssessmentRequest;
import com.reverde.incident.entity.DamageAssessment;
import com.reverde.incident.service.DamageAssessmentService;

import io.swagger.v3.oas.annotations.Operation;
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

    public DamageAssessmentController(
            DamageAssessmentService damageAssessmentService) {

        this.damageAssessmentService = damageAssessmentService;
    }

    // CREATE
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a damage assessment")
    public DamageAssessment createAssessment(
            @Valid @RequestBody DamageAssessmentRequest request) {

        return damageAssessmentService.createAssessment(request);
    }

    // READ ALL
    @GetMapping
    @Operation(summary = "Retrieve all damage assessments")
    public List<DamageAssessment> getAllAssessments() {

        return damageAssessmentService.getAllAssessments();
    }

    // READ BY ID
    @GetMapping("/{id}")
    @Operation(summary = "Retrieve a damage assessment by ID")
    public DamageAssessment getAssessmentById(
            @PathVariable Long id) {

        return damageAssessmentService.getAssessmentById(id);
    }

    // UPDATE
    @PutMapping("/{id}")
    @Operation(summary = "Update a damage assessment")
    public DamageAssessment updateAssessment(
            @PathVariable Long id,
            @Valid @RequestBody DamageAssessmentRequest request) {

        return damageAssessmentService.updateAssessment(id, request);
    }

    // DELETE
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a damage assessment")
    public void deleteAssessment(@PathVariable Long id) {

        damageAssessmentService.deleteAssessment(id);
    }
}