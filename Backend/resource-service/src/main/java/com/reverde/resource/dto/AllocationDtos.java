package com.reverde.resource.dto;

import com.reverde.resource.entity.AllocationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Request and response bodies for equipment allocations. */
public final class AllocationDtos {

    private AllocationDtos() { }

    @Schema(name = "AllocationRequest")
    public record AllocationRequest(
            @Schema(example = "1") @NotNull @Positive Long equipmentId,
            @Schema(description = "Optional RecoveryProject.id (UUID) owned by recovery-service",
                    example = "3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11")
            UUID recoveryProjectId,
            @Schema(example = "3") @NotNull @Positive Integer quantity,
            @Schema(description = "Defaults to today", example = "2026-12-01") LocalDate allocatedOn,
            @Schema(example = "Pumps for replanting site irrigation") @Size(max = 500) String notes) { }

    @Schema(name = "AllocationUpdateRequest")
    public record AllocationUpdateRequest(
            @Schema(example = "3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11") UUID recoveryProjectId,
            @Schema(example = "2") @NotNull @Positive Integer quantity,
            @Schema(example = "2026-12-01") @NotNull LocalDate allocatedOn,
            @Size(max = 500) String notes) { }

    @Schema(name = "AllocationResponse")
    public record AllocationResponse(
            Long id,
            Long equipmentId,
            String equipmentName,
            UUID recoveryProjectId,
            Integer quantity,
            LocalDate allocatedOn,
            LocalDate returnedOn,
            AllocationStatus status,
            String notes,
            Instant createdAt,
            Instant updatedAt) { }
}
