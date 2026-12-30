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
import com.reverde.volunteer.export.PdfReport;
import com.reverde.volunteer.export.VolunteerExportService;
import com.reverde.volunteer.dto.VolunteerDtos.EnrollmentRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/registrations")
@Tag(name = "Registrations", description = "Register volunteers for activities and track attendance.")
public class RegistrationController {
    private final VolunteerDomainService service;
    private final VolunteerCaller caller;
    private final VolunteerExportService export;
    public RegistrationController(VolunteerDomainService service, VolunteerCaller caller, VolunteerExportService export) {
        this.service = service; this.caller = caller; this.export = export;
    }
    @GetMapping @Operation(summary = "List registrations", description = "Optional filters, search and sort. By default: newest first.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid filter or sort value")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer or activity not found")
    public List<RegistrationResponse> list(
            @RequestParam(required = false) Long volunteerId, @RequestParam(required = false) Long activityId,
            @RequestParam(required = false) Boolean attended,
            @Parameter(description = "Text contained in the volunteer or activity name") @RequestParam(required = false) String search,
            @Parameter(description = "id, volunteerName, activityName, activityDate or attended, then ,asc or ,desc", example = "volunteerName,asc")
            @RequestParam(required = false) String sort) {
        caller.requireOfficer();
        return service.registrations(volunteerId, activityId, attended, search, sort);
    }
    @GetMapping(value = "/export", produces = "application/pdf") @Operation(summary = "Download the registrations as a PDF",
        description = "Same filters, search and sort as the list.")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
        schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Invalid filter or sort value")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer or activity not found")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) Long volunteerId, @RequestParam(required = false) Long activityId,
            @RequestParam(required = false) Boolean attended,
            @Parameter(description = "Text contained in the volunteer or activity name") @RequestParam(required = false) String search,
            @Parameter(description = "id, volunteerName, activityName, activityDate or attended, then ,asc or ,desc", example = "volunteerName,asc")
            @RequestParam(required = false) String sort) {
        caller.requireOfficer();
        return PdfReport.download("registrations.pdf", export.registrations(volunteerId, activityId, attended, search, sort));
    }
    @GetMapping(value = "/me/export", produces = "application/pdf") @Operation(summary = "Download my enrollments as a PDF")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
        schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer")
    @ApiResponse(responseCode = "404", description = "No volunteer profile for this account")
    public ResponseEntity<byte[]> exportMine() {
        caller.requireVolunteer(); return PdfReport.download("my-enrollments.pdf", export.ownRegistrations(caller.subject()));
    }
    @GetMapping("/me") @Operation(summary = "List my activity enrollments")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer")
    @ApiResponse(responseCode = "404", description = "No volunteer profile for this account")
    public List<RegistrationResponse> mine() { caller.requireVolunteer(); return service.registrationsForSubject(caller.subject()); }
    @GetMapping("/me/{id}") @Operation(summary = "Get one of my enrollments")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer")
    @ApiResponse(responseCode = "404", description = "Not found, or it belongs to another volunteer")
    public RegistrationResponse mineById(@PathVariable Long id) { caller.requireVolunteer(); return service.ownRegistration(caller.subject(), id); }
    @PostMapping("/me") @Operation(summary = "Enroll in an available activity")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer")
    @ApiResponse(responseCode = "404", description = "Activity or volunteer profile not found")
    @ApiResponse(responseCode = "409", description = "Already enrolled, or no places remain")
    public ResponseEntity<RegistrationResponse> enroll(@Valid @RequestBody EnrollmentRequest request) {
        caller.requireVolunteer();
        RegistrationResponse saved = service.enroll(caller.subject(), request.activityId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @DeleteMapping("/me/{id}") @Operation(summary = "Cancel my enrollment")
    @ApiResponse(responseCode = "204", description = "Enrollment cancelled: its place is free again")
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer")
    @ApiResponse(responseCode = "404", description = "Not found, or it belongs to another volunteer")
    public ResponseEntity<Void> cancelMine(@PathVariable Long id) {
        caller.requireVolunteer(); service.cancelOwnRegistration(caller.subject(), id); return ResponseEntity.noContent().build();
    }
    @GetMapping("/{id}") @Operation(summary = "Get a registration")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Registration not found")
    public RegistrationResponse get(@PathVariable Long id) { caller.requireOfficer(); return service.registration(id); }
    @PostMapping @Operation(summary = "Register a volunteer for an activity")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer or activity not found")
    @ApiResponse(responseCode = "409", description = "Already registered, or no places remain")
    public ResponseEntity<RegistrationResponse> create(@Valid @RequestBody RegistrationRequest request) {
        caller.requireOfficer();
        RegistrationResponse saved = service.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update registration attendance")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Registration not found")
    public RegistrationResponse update(@PathVariable Long id, @Valid @RequestBody RegistrationUpdate request) { caller.requireOfficer(); return service.updateRegistration(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Cancel a registration")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Registration not found")
    public ResponseEntity<Void> delete(@PathVariable Long id) { caller.requireOfficer(); service.deleteRegistration(id); return ResponseEntity.noContent().build(); }
}
