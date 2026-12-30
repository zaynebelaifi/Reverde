package com.reverde.resource.controller;

import com.reverde.resource.dto.RecoveryProjectDtos.RecoveryProjectRefResponse;
import com.reverde.resource.service.RecoveryProjectRefService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recovery-projects")
@Tag(name = "Recovery projects (received)",
        description = "Projects announced by recovery-service through RabbitMQ (RecoveryProjectCreated)")
public class RecoveryProjectRefController {

    private final RecoveryProjectRefService service;

    public RecoveryProjectRefController(RecoveryProjectRefService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List the recovery projects received asynchronously",
            description = "Local read model filled by the RecoveryProjectCreated consumer; newest first. "
                    + "Used to choose a project when allocating equipment.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public List<RecoveryProjectRefResponse> findAll() {
        return service.findAll();
    }
}
