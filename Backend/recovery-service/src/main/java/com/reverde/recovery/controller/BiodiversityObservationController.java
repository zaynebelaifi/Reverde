package com.reverde.recovery.controller;

import com.reverde.recovery.domain.RecoveryBiodiversityObservation;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.service.BiodiversityObservationService;
import io.swagger.v3.oas.annotations.Operation;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects/{projectId}/biodiversity-observations")
public class BiodiversityObservationController {
    private final BiodiversityObservationService observations;

    public BiodiversityObservationController(BiodiversityObservationService observations) {
        this.observations = observations;
    }

    @GetMapping
    @Operation(tags = {"Biodiversity integration"}, summary = "List approved observations in the project's forest zone")
    public PageResult<RecoveryBiodiversityObservation> forProject(@PathVariable UUID projectId,
        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return observations.forProject(projectId, page, size);
    }
}
