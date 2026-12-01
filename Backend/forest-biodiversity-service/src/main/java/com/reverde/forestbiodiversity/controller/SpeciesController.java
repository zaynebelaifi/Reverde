package com.reverde.forestbiodiversity.controller;

import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.reverde.forestbiodiversity.dto.ForestDtos.SpeciesRequest;
import com.reverde.forestbiodiversity.dto.ForestDtos.SpeciesResponse;
import com.reverde.forestbiodiversity.service.ForestDomainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/species")
@Tag(name = "Species", description = "Manage species catalog records.")
public class SpeciesController {
    private final ForestDomainService service;
    public SpeciesController(ForestDomainService service) { this.service = service; }
    @GetMapping @Operation(summary = "List species")
    public List<SpeciesResponse> list() { return service.species(); }
    @GetMapping("/{id}") @Operation(summary = "Get a species")
    public SpeciesResponse get(@PathVariable Long id) { return service.species(id); }
    @PostMapping @Operation(summary = "Create a species")
    public ResponseEntity<SpeciesResponse> create(@Valid @RequestBody SpeciesRequest request) {
        SpeciesResponse saved = service.createSpecies(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update a species")
    public SpeciesResponse update(@PathVariable Long id, @Valid @RequestBody SpeciesRequest request) { return service.updateSpecies(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Delete an unused species")
    public ResponseEntity<Void> delete(@PathVariable Long id) { service.deleteSpecies(id); return ResponseEntity.noContent().build(); }
}
