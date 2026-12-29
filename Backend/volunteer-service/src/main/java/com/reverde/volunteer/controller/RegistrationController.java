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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.reverde.volunteer.dto.VolunteerDtos.RegistrationRequest;
import com.reverde.volunteer.dto.VolunteerDtos.RegistrationResponse;
import com.reverde.volunteer.dto.VolunteerDtos.RegistrationUpdate;
import com.reverde.volunteer.service.VolunteerDomainService;
import com.reverde.volunteer.security.VolunteerCaller;
import com.reverde.volunteer.dto.VolunteerDtos.EnrollmentRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/registrations")
@Tag(name = "Registrations", description = "Register volunteers for activities and track attendance.")
public class RegistrationController {
    private final VolunteerDomainService service;
    private final VolunteerCaller caller;
    public RegistrationController(VolunteerDomainService service, VolunteerCaller caller) { this.service = service; this.caller = caller; }
    @GetMapping @Operation(summary = "List registrations, optionally filtered by volunteer or activity")
    public List<RegistrationResponse> list(@RequestParam(required = false) Long volunteerId,
                                           @RequestParam(required = false) Long activityId) {
        caller.requireOfficer();
        return service.registrations(volunteerId, activityId);
    }
    @GetMapping("/me") @Operation(summary = "List my activity enrollments")
    public List<RegistrationResponse> mine() { caller.requireVolunteer(); return service.registrationsForSubject(caller.subject()); }
    @PostMapping("/me") @Operation(summary = "Enroll in an available activity")
    public ResponseEntity<RegistrationResponse> enroll(@Valid @RequestBody EnrollmentRequest request) {
        caller.requireVolunteer();
        RegistrationResponse saved = service.enroll(caller.subject(), request.activityId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @DeleteMapping("/me/{id}") @Operation(summary = "Cancel my enrollment")
    public ResponseEntity<Void> cancelMine(@PathVariable Long id) {
        caller.requireVolunteer(); service.cancelOwnRegistration(caller.subject(), id); return ResponseEntity.noContent().build();
    }
    @PostMapping @Operation(summary = "Register a volunteer for an activity")
    public ResponseEntity<RegistrationResponse> create(@Valid @RequestBody RegistrationRequest request) {
        caller.requireOfficer();
        RegistrationResponse saved = service.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update registration attendance")
    public RegistrationResponse update(@PathVariable Long id, @Valid @RequestBody RegistrationUpdate request) { caller.requireOfficer(); return service.updateRegistration(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Cancel a registration")
    public ResponseEntity<Void> delete(@PathVariable Long id) { caller.requireOfficer(); service.deleteRegistration(id); return ResponseEntity.noContent().build(); }
}
