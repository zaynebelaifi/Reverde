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
import com.reverde.volunteer.dto.VolunteerDtos.VolunteerRequest;
import com.reverde.volunteer.dto.VolunteerDtos.VolunteerResponse;
import com.reverde.volunteer.service.VolunteerDomainService;
import com.reverde.volunteer.security.VolunteerCaller;
import com.reverde.volunteer.export.PdfReport;
import com.reverde.volunteer.export.VolunteerExportService;
import com.reverde.volunteer.dto.VolunteerDtos.VolunteerJoinRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/volunteers")
@Tag(name = "Volunteers", description = "Manage volunteer profiles and availability.")
public class VolunteerController {
    private final VolunteerDomainService service;
    private final VolunteerCaller caller;
    private final VolunteerExportService export;
    public VolunteerController(VolunteerDomainService service, VolunteerCaller caller, VolunteerExportService export) {
        this.service = service; this.caller = caller; this.export = export;
    }
    @GetMapping @Operation(summary = "List volunteers", description = "Optional search, availability filter and sort.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid availability or sort value")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    public List<VolunteerResponse> list(
            @Parameter(description = "Text contained in the name or email") @RequestParam(required = false) String search,
            @Parameter(description = "AVAILABLE, LIMITED or UNAVAILABLE") @RequestParam(required = false) String availability,
            @Parameter(description = "id, name, email or availability, then ,asc or ,desc", example = "name,asc")
            @RequestParam(required = false) String sort) {
        caller.requireOfficer(); return service.volunteers(search, availability, sort);
    }
    @GetMapping(value = "/export", produces = "application/pdf") @Operation(summary = "Download the volunteers as a PDF",
        description = "Same search, filter and sort as the list.")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
        schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Invalid availability or sort value")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    public ResponseEntity<byte[]> export(
            @Parameter(description = "Text contained in the name or email") @RequestParam(required = false) String search,
            @Parameter(description = "AVAILABLE, LIMITED or UNAVAILABLE") @RequestParam(required = false) String availability,
            @Parameter(description = "id, name, email or availability, then ,asc or ,desc", example = "name,asc")
            @RequestParam(required = false) String sort) {
        caller.requireOfficer(); return PdfReport.download("volunteers.pdf", export.volunteers(search, availability, sort));
    }
    @GetMapping("/me") @Operation(summary = "Get my volunteer profile")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "The account is not a volunteer yet")
    @ApiResponse(responseCode = "404", description = "No volunteer profile for this account")
    public VolunteerResponse me() { caller.requireVolunteer(); return service.volunteerForSubject(caller.subject()); }
    @PostMapping("/me") @Operation(summary = "Join ReVerde as a volunteer",
        description = "Creates a profile for the signed-in account and grants the VOLUNTEER Keycloak role. A reporter can retry safely if sign-in needs to be repeated.")
    @ApiResponse(responseCode = "200", description = "Profile ready and VOLUNTEER role granted: sign in again to use it", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only a reporter or volunteer can join")
    @ApiResponse(responseCode = "409", description = "The email already belongs to another profile")
    @ApiResponse(responseCode = "503", description = "Keycloak could not grant the role")
    public ResponseEntity<VolunteerResponse> join(@Valid @RequestBody VolunteerJoinRequest request) {
        caller.requireCanJoin();
        VolunteerResponse saved = service.joinVolunteer(caller.subject(), caller.name(), caller.email(), request.availability());
        return ResponseEntity.ok(saved);
    }
    @GetMapping("/{id}") @Operation(summary = "Get a volunteer")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer not found")
    public VolunteerResponse get(@PathVariable Long id) { caller.requireOfficer(); return service.volunteer(id); }
    @PostMapping @Operation(summary = "Create a volunteer profile")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "409", description = "The email is already used")
    public ResponseEntity<VolunteerResponse> create(@Valid @RequestBody VolunteerRequest request) {
        caller.requireOfficer();
        VolunteerResponse saved = service.createVolunteer(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update a volunteer profile")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer not found")
    @ApiResponse(responseCode = "409", description = "The email is already used")
    public VolunteerResponse update(@PathVariable Long id, @Valid @RequestBody VolunteerRequest request) { caller.requireOfficer(); return service.updateVolunteer(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Delete a volunteer without registrations")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Volunteer not found")
    @ApiResponse(responseCode = "409", description = "The volunteer still has registrations")
    public ResponseEntity<Void> delete(@PathVariable Long id) { caller.requireOfficer(); service.deleteVolunteer(id); return ResponseEntity.noContent().build(); }
}
