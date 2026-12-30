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
import com.reverde.volunteer.export.PdfReport;
import com.reverde.volunteer.export.VolunteerExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/activities")
@Tag(name = "Activities", description = "Schedule volunteer activities, optionally linked to a recovery project.")
public class ActivityController {
    private final VolunteerDomainService service;
    private final VolunteerCaller caller;
    private final VolunteerExportService export;
    public ActivityController(VolunteerDomainService service, VolunteerCaller caller, VolunteerExportService export) {
        this.service = service; this.caller = caller; this.export = export;
    }
    @GetMapping @Operation(summary = "List activities", description = "Optional recovery project filter, search and sort. By default: by date, then name.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "recoveryProjectId is not a UUID, or invalid sort value")
    public List<ActivityResponse> list(
            @RequestParam(required = false) UUID recoveryProjectId,
            @Parameter(description = "Text contained in the name or location") @RequestParam(required = false) String search,
            @Parameter(description = "id, name, date, location or capacity, then ,asc or ,desc", example = "date,desc")
            @RequestParam(required = false) String sort) {
        caller.requireSignedIn(); return service.activities(recoveryProjectId, search, sort);
    }
    @GetMapping(value = "/export", produces = "application/pdf") @Operation(summary = "Download the activities as a PDF",
        description = "Same filter, search and sort as the list.")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
        schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "recoveryProjectId is not a UUID, or invalid sort value")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) UUID recoveryProjectId,
            @Parameter(description = "Text contained in the name or location") @RequestParam(required = false) String search,
            @Parameter(description = "id, name, date, location or capacity, then ,asc or ,desc", example = "date,desc")
            @RequestParam(required = false) String sort) {
        caller.requireSignedIn(); return PdfReport.download("activities.pdf", export.activities(recoveryProjectId, search, sort));
    }
    @GetMapping("/{id}") @Operation(summary = "Get an activity")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Activity not found")
    public ActivityResponse get(@PathVariable Long id) { caller.requireSignedIn(); return service.activity(id); }
    @PostMapping @Operation(summary = "Create an activity",
        description = "When recoveryProjectId is given, the project is checked synchronously with recovery-service (GET /projects/{projectId} through Eureka): unknown project 404, recovery-service unavailable 503.")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Recovery project not found")
    @ApiResponse(responseCode = "503", description = "recovery-service is unavailable: nothing is saved")
    public ResponseEntity<ActivityResponse> create(@Valid @RequestBody ActivityRequest request) {
        caller.requireOfficer();
        ActivityResponse saved = service.createActivity(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(saved.id()).toUri();
        return ResponseEntity.created(location).body(saved);
    }
    @PutMapping("/{id}") @Operation(summary = "Update an activity",
        description = "The recovery project, when given, is checked again with recovery-service (404 / 503 as on creation).")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Activity or recovery project not found")
    @ApiResponse(responseCode = "409", description = "Capacity is lower than the current enrollments")
    @ApiResponse(responseCode = "503", description = "recovery-service is unavailable: nothing is saved")
    public ActivityResponse update(@PathVariable Long id, @Valid @RequestBody ActivityRequest request) { caller.requireOfficer(); return service.updateActivity(id, request); }
    @DeleteMapping("/{id}") @Operation(summary = "Delete an activity without registrations")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or administrator can do this")
    @ApiResponse(responseCode = "404", description = "Activity not found")
    @ApiResponse(responseCode = "409", description = "The activity still has registrations")
    public ResponseEntity<Void> delete(@PathVariable Long id) { caller.requireOfficer(); service.deleteActivity(id); return ResponseEntity.noContent().build(); }
}
