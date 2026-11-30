package com.reverde.volunteer.controller;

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
import com.reverde.volunteer.dto.VolunteerDtos.VolunteerRequest;
import com.reverde.volunteer.dto.VolunteerDtos.VolunteerResponse;
import com.reverde.volunteer.service.VolunteerDomainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/volunteers")
@Tag(name = "Volunteers", description = "Manage volunteer profiles and availability.")
public class VolunteerController {
    private final VolunteerDomainService service;
    public VolunteerController(VolunteerDomainService service) { this.service = service; }
    @GetMapping @Operation(summary = "List volunteers")
    public List<VolunteerResponse> list() { return service.volunteers(); }
    @GetMapping("/{id}") @Operation(summary = "Get a volunteer")
    public VolunteerResponse get(@PathVariable Long id) { return service.volunteer(id); }
    @PostMapping @Operation(summary = "Create a volunteer profile")
    public ResponseEntity<VolunteerResponse> create(@Valid @RequestBody VolunteerRequest request) {
        VolunteerResponse saved = service.createVolunteer(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update a volunteer profile")
    public VolunteerResponse update(@PathVariable Long id, @Valid @RequestBody VolunteerRequest request) { return service.updateVolunteer(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Delete a volunteer without registrations")
    public ResponseEntity<Void> delete(@PathVariable Long id) { service.deleteVolunteer(id); return ResponseEntity.noContent().build(); }
}
