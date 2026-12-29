package com.reverde.firerisk.controller;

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
@RequestMapping("/risk-thresholds")
public class RiskThresholdController {
    private final RiskThresholdRepository repository;

    public RiskThresholdController(RiskThresholdRepository repository) { this.repository = repository; }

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

    @GetMapping
    public List<RiskThresholdResponse> list() { return repository.findAll().stream().map(this::toResponse).toList(); }

    @GetMapping("/{id}")
    public RiskThresholdResponse get(@PathVariable Long id) { return toResponse(find(id)); }

    @PutMapping("/{id}")
    public RiskThresholdResponse update(@PathVariable Long id, @Valid @RequestBody RiskThresholdRequest request) {
        RiskThreshold entity = find(id);
        ThresholdRules.check(id, request.riskLevel(), request.minimumScore(), request.maximumScore(), repository.findAll());
        apply(entity, request);
        try { return toResponse(repository.save(entity)); }
        catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A threshold already exists for this risk level");
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { repository.delete(find(id)); }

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