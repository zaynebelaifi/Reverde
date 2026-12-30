package com.reverde.volunteer.controller;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.reverde.volunteer.dto.VolunteerDtos.RecoveryProjectRefResponse;
import com.reverde.volunteer.service.RecoveryProjectRefService;
import com.reverde.volunteer.security.VolunteerCaller;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/recovery-projects")
@Tag(name = "Recovery projects (received)", description = "Projects announced by recovery-service through RabbitMQ (RecoveryProjectCreated).")
public class RecoveryProjectRefController {
    private final RecoveryProjectRefService service;
    private final VolunteerCaller caller;
    public RecoveryProjectRefController(RecoveryProjectRefService service, VolunteerCaller caller) { this.service = service; this.caller = caller; }
    @GetMapping @Operation(summary = "List the recovery projects received asynchronously",
        description = "Local read model filled by the RecoveryProjectCreated consumer, newest first.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public List<RecoveryProjectRefResponse> findAll() { caller.requireSignedIn(); return service.findAll(); }
}
