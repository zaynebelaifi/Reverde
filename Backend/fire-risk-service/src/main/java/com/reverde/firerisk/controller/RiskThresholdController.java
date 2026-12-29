package com.reverde.firerisk.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.reverde.firerisk.dto.RiskThresholdRequest;
import com.reverde.firerisk.dto.RiskThresholdResponse;
import com.reverde.firerisk.entity.RiskThreshold;
import com.reverde.firerisk.repository.RiskThresholdRepository;
import com.reverde.firerisk.service.ThresholdRules;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@Tag(name = "Risk thresholds", description = "Score range of each risk level. Everyone signed in can read; only admins can change.")
@RequestMapping("/risk-thresholds")
public class RiskThresholdController {
    private final RiskThresholdRepository repository;

    public RiskThresholdController(RiskThresholdRepository repository) { this.repository = repository; }

    @Operation(summary = "Add a threshold",
            description = "Admin only. One range per level, without overlap, in the order LOW, MODERATE, HIGH, VERY_HIGH.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an admin can change thresholds")
    @ApiResponse(responseCode = "409", description = "The level already has a threshold, or the ranges overlap")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RiskThresholdResponse create(@Valid @RequestBody RiskThresholdRequest request) {
        ThresholdRules.check(null, request.riskLevel(), request.minimumScore(), request.maximumScore(), repository.findAll());
        RiskThreshold entity = new RiskThreshold();
        apply(entity, request);
        try { return toResponse(repository.save(entity)); }
        catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A threshold already exists for this risk level");
        }
    }

    @Operation(summary = "List thresholds",
            description = "The configured ranges. A score outside every range uses the default limits.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public List<RiskThresholdResponse> list() { return repository.findAll().stream().map(this::toResponse).toList(); }

    @Operation(summary = "Get a threshold",
            description = "One threshold.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Risk threshold not found")
    @GetMapping("/{id}")
    public RiskThresholdResponse get(@Parameter(description = "Threshold id", example = "1") @PathVariable Long id) { return toResponse(find(id)); }

    @Operation(summary = "Edit a threshold",
            description = "Admin only. The same rules as when adding one.")
    @ApiResponse(responseCode = "200", description = "Updated", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an admin can change thresholds")
    @ApiResponse(responseCode = "404", description = "Risk threshold not found")
    @ApiResponse(responseCode = "409", description = "The level already has a threshold, or the ranges overlap")
    @PutMapping("/{id}")
    public RiskThresholdResponse update(@Parameter(description = "Threshold id", example = "1") @PathVariable Long id, @Valid @RequestBody RiskThresholdRequest request) {
        RiskThreshold entity = find(id);
        ThresholdRules.check(id, request.riskLevel(), request.minimumScore(), request.maximumScore(), repository.findAll());
        apply(entity, request);
        try { return toResponse(repository.save(entity)); }
        catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A threshold already exists for this risk level");
        }
    }

    @Operation(summary = "Delete a threshold",
            description = "Admin only.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an admin can change thresholds")
    @ApiResponse(responseCode = "404", description = "Risk threshold not found")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Threshold id", example = "1") @PathVariable Long id) { repository.delete(find(id)); }

    private RiskThreshold find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Risk threshold not found"));
    }

    private void apply(RiskThreshold entity, RiskThresholdRequest request) {
        entity.setRiskLevel(request.riskLevel());
        entity.setMinimumScore(request.minimumScore());
        entity.setMaximumScore(request.maximumScore());
    }

    private RiskThresholdResponse toResponse(RiskThreshold entity) {
        return new RiskThresholdResponse(entity.getId(), entity.getRiskLevel(), entity.getMinimumScore(), entity.getMaximumScore());
    }
}