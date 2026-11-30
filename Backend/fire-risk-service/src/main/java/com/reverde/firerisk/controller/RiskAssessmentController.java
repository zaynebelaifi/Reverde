package com.reverde.firerisk.controller;

import com.reverde.firerisk.dto.RiskAssessmentRequest;
import com.reverde.firerisk.dto.RiskAssessmentResponse;
import com.reverde.firerisk.entity.RiskAssessment;
import com.reverde.firerisk.entity.WeatherRecord;
import com.reverde.firerisk.repository.RiskAssessmentRepository;
import com.reverde.firerisk.repository.WeatherRecordRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/risk-assessments")
public class RiskAssessmentController {
    private final RiskAssessmentRepository repository;
    private final WeatherRecordRepository weatherRecords;

    public RiskAssessmentController(RiskAssessmentRepository repository, WeatherRecordRepository weatherRecords) {
        this.repository = repository;
        this.weatherRecords = weatherRecords;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RiskAssessmentResponse create(@Valid @RequestBody RiskAssessmentRequest request) {
        return toResponse(repository.save(apply(new RiskAssessment(), request)));
    }

    @GetMapping
    public List<RiskAssessmentResponse> list() { return repository.findAll().stream().map(this::toResponse).toList(); }

    @GetMapping("/{id}")
    public RiskAssessmentResponse get(@PathVariable Long id) { return toResponse(find(id)); }

    @PutMapping("/{id}")
    public RiskAssessmentResponse update(@PathVariable Long id, @Valid @RequestBody RiskAssessmentRequest request) {
        return toResponse(repository.save(apply(find(id), request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { repository.delete(find(id)); }

    private RiskAssessment find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Risk assessment not found"));
    }

    private RiskAssessment apply(RiskAssessment entity, RiskAssessmentRequest request) {
        entity.setForestZone(request.forestZone());
        entity.setRiskScore(request.riskScore());
        entity.setRiskLevel(request.riskLevel());
        entity.setAssessedAt(request.assessedAt());
        WeatherRecord weather = request.weatherRecordId() == null ? null : weatherRecords.findById(request.weatherRecordId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Weather record not found"));
        entity.setWeatherRecord(weather);
        return entity;
    }

    private RiskAssessmentResponse toResponse(RiskAssessment entity) {
        return new RiskAssessmentResponse(entity.getId(), entity.getForestZone(), entity.getRiskScore(), entity.getRiskLevel(),
                entity.getAssessedAt(), entity.getWeatherRecord() == null ? null : entity.getWeatherRecord().getId());
    }
}