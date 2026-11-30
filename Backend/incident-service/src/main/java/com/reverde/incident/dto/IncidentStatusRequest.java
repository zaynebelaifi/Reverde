package com.reverde.incident.dto;

import com.reverde.incident.entity.IncidentStatus;
import jakarta.validation.constraints.NotNull;

public record IncidentStatusRequest(

        @NotNull(message = "Status is required")
        IncidentStatus status

) {
}