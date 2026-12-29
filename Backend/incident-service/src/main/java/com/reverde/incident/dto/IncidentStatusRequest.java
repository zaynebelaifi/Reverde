package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.incident.entity.IncidentStatus;
import jakarta.validation.constraints.NotNull;

@Schema(description = "New status")
public record IncidentStatusRequest(

        @NotNull(message = "Status is required")
        @Schema(description = "The next status: VERIFIED, then CLOSED", example = "VERIFIED")
        IncidentStatus status

) {
}