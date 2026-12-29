package com.reverde.firerisk.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.reverde.firerisk.dto.LatestRiskAssessmentResponse;
import com.reverde.firerisk.dto.RiskAssessmentRequest;
import com.reverde.firerisk.dto.RiskAssessmentResponse;
import com.reverde.firerisk.service.RiskAssessmentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Risk assessments", description = "Fire risk of the forest zones, from 0 to 100. Everyone signed in can read; officers and admins can change.")
@RequestMapping("/risk-assessments")
public class RiskAssessmentController {
    private final RiskAssessmentService service;

    public RiskAssessmentController(RiskAssessmentService service) {
        this.service = service;
    }

    @Operation(summary = "Add a risk assessment by hand",
            description = "Officer or admin. The level is calculated from the score with the thresholds, so riskLevel can be left out. The source is MANUAL.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data, or riskLevel does not match the score")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Forest zone or weather record not found")
    @ApiResponse(responseCode = "502", description = "Forest & Biodiversity sent an invalid answer")
    @ApiResponse(responseCode = "503", description = "Forest & Biodiversity is not available")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RiskAssessmentResponse create(@Valid @RequestBody RiskAssessmentRequest request) {
        return service.create(request);
    }

    @Operation(summary = "List risk assessments",
            description = "All risk assessments.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public List<RiskAssessmentResponse> list() {
        return service.list();
    }

    @Operation(summary = "Get the latest risk of a forest zone",
            description = "Used by Incidents to show the fire risk of a zone. The most recent assessment date wins.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "forestZoneId is missing or not positive")
    @ApiResponse(responseCode = "404", description = "This zone has no risk assessment")
    @GetMapping("/latest")
    public LatestRiskAssessmentResponse latest(@Parameter(description = "Forest zone id", example = "5") @RequestParam Long forestZoneId) {
        return service.getLatestForZone(forestZoneId);
    }

    @Operation(summary = "Get a risk assessment",
            description = "One risk assessment.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Risk assessment not found")
    @GetMapping("/{id}")
    public RiskAssessmentResponse get(@Parameter(description = "Risk assessment id", example = "1") @PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Edit a risk assessment",
            description = "Officer or admin. The level is calculated again and the source becomes MANUAL.")
    @ApiResponse(responseCode = "200", description = "Updated", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data, or riskLevel does not match the score")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Risk assessment, forest zone or weather record not found")
    @ApiResponse(responseCode = "502", description = "Forest & Biodiversity sent an invalid answer")
    @ApiResponse(responseCode = "503", description = "Forest & Biodiversity is not available")
    @PutMapping("/{id}")
    public RiskAssessmentResponse update(@Parameter(description = "Risk assessment id", example = "1") @PathVariable Long id,
            @Valid @RequestBody RiskAssessmentRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Delete a risk assessment",
            description = "Officer or admin.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Risk assessment not found")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Risk assessment id", example = "1") @PathVariable Long id) {
        service.delete(id);
    }
}