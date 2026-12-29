package com.reverde.volunteer.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.reverde.volunteer.dto.VolunteerDtos.ActivityRequest;
import com.reverde.volunteer.dto.VolunteerDtos.ActivityResponse;
import com.reverde.volunteer.service.VolunteerDomainService;
import com.reverde.volunteer.security.VolunteerCaller;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/activities")
@Tag(name = "Activities", description = "Schedule volunteer activities, optionally linked to a recovery project.")
public class ActivityController {
    private final VolunteerDomainService service;
    private final VolunteerCaller caller;
    public ActivityController(VolunteerDomainService service, VolunteerCaller caller) { this.service = service; this.caller = caller; }
    @GetMapping @Operation(summary = "List activities, optionally filtered by recovery project")
    public List<ActivityResponse> list(@RequestParam(required = false) UUID recoveryProjectId) { caller.requireSignedIn(); return service.activities(recoveryProjectId); }
    @GetMapping("/{id}") @Operation(summary = "Get an activity")
    public ActivityResponse get(@PathVariable Long id) { caller.requireSignedIn(); return service.activity(id); }
    @PostMapping @Operation(summary = "Create an activity",
        description = "When recoveryProjectId is given, the project is checked synchronously with recovery-service (GET /projects/{projectId} through Eureka): unknown project 404, recovery-service unavailable 503.")
    public ResponseEntity<ActivityResponse> create(@Valid @RequestBody ActivityRequest request) {
        caller.requireOfficer();
        ActivityResponse saved = service.createActivity(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update an activity",
        description = "The recovery project, when given, is checked again with recovery-service (404 / 503 as on creation).")
    public ActivityResponse update(@PathVariable Long id, @Valid @RequestBody ActivityRequest request) { caller.requireOfficer(); return service.updateActivity(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Delete an activity without registrations")
    public ResponseEntity<Void> delete(@PathVariable Long id) { caller.requireOfficer(); service.deleteActivity(id); return ResponseEntity.noContent().build(); }
}
