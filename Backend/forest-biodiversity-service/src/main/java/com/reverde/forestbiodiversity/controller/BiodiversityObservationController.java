package com.reverde.forestbiodiversity.controller;

import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.reverde.forestbiodiversity.dto.ForestDtos.ObservationRequest;
import com.reverde.forestbiodiversity.dto.ForestDtos.ObservationResponse;
import com.reverde.forestbiodiversity.service.ForestDomainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/biodiversity-observations")
@Tag(name = "Biodiversity observations", description = "Record observations of known species in forest zones.")
public class BiodiversityObservationController {
    private final ForestDomainService service;
    public BiodiversityObservationController(ForestDomainService service) { this.service = service; }
    @GetMapping @Operation(summary = "List observations, optionally filtered by zone or species")
    public List<ObservationResponse> list(@RequestParam(required = false) Long forestZoneId,
                                          @RequestParam(required = false) Long speciesId) {
        return service.observations(forestZoneId, speciesId);
    }
    @PostMapping @Operation(summary = "Record a biodiversity observation")
    public ResponseEntity<ObservationResponse> create(@Valid @RequestBody ObservationRequest request) {
        ObservationResponse saved = service.createObservation(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
}
