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
import com.reverde.forestbiodiversity.dto.ForestDtos.*;
import com.reverde.forestbiodiversity.service.ForestDomainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/forest-zones")
@Tag(name = "Forest zones", description = "Manage forest zones and the species recorded there.")
public class ForestZoneController {
    private final ForestDomainService service;
    public ForestZoneController(ForestDomainService service) { this.service = service; }

    @GetMapping @Operation(summary = "List forest zones")
    public List<ZoneResponse> list() { return service.zones(); }

    @GetMapping("/{id}") @Operation(summary = "Get a forest zone")
    public ZoneResponse get(@PathVariable Long id) { return service.zone(id); }

    @PostMapping @Operation(summary = "Create a forest zone")
    public ResponseEntity<ZoneResponse> create(@Valid @RequestBody ZoneRequest request) {
        ZoneResponse saved = service.createZone(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }

    @PutMapping("/{id}") @Operation(summary = "Update a forest zone")
    public ZoneResponse update(@PathVariable Long id, @Valid @RequestBody ZoneRequest request) { return service.updateZone(id, request); }

    @DeleteMapping("/{id}") @Operation(summary = "Delete an unused forest zone")
    public ResponseEntity<Void> delete(@PathVariable Long id) { service.deleteZone(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/{id}/species") @Operation(summary = "List species recorded in a forest zone")
    public List<ForestSpeciesResponse> species(@PathVariable Long id) { return service.speciesInZone(id); }

    @PostMapping("/{id}/species") @Operation(summary = "Record a species in a forest zone")
    public ResponseEntity<ForestSpeciesResponse> addSpecies(@PathVariable Long id, @Valid @RequestBody SpeciesLinkRequest request) {
        ForestSpeciesResponse saved = service.addSpeciesToZone(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{speciesId}").buildAndExpand(saved.speciesId()).toUri();
        return ResponseEntity.created(location).body(saved);
    }

    @DeleteMapping("/{id}/species/{speciesId}") @Operation(summary = "Remove a species from a forest zone")
    public ResponseEntity<Void> removeSpecies(@PathVariable Long id, @PathVariable Long speciesId) {
        service.removeSpeciesFromZone(id, speciesId); return ResponseEntity.noContent().build();
    }
}
