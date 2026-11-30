package com.reverde.resource.dto;

import com.reverde.resource.entity.AllocationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;

/** Request and response bodies for equipment allocations. */
public final class AllocationDtos {

    private AllocationDtos() { }

    @Schema(name = "AllocationRequest")
    public record AllocationRequest(
            @Schema(example = "1") @NotNull @Positive Long equipmentId,
            @Schema(description = "Optional RecoveryProject.id owned by recovery-service", example = "45")
            @Positive Long recoveryProjectId,
            @Schema(example = "3") @NotNull @Positive Integer quantity,
            @Schema(description = "Defaults to today", example = "2026-12-01") LocalDate allocatedOn,
            @Schema(example = "Pumps for replanting site irrigation") @Size(max = 500) String notes) { }

    @Schema(name = "AllocationUpdateRequest")
    public record AllocationUpdateRequest(
            @Schema(example = "45") @Positive Long recoveryProjectId,
            @Schema(example = "2") @NotNull @Positive Integer quantity,
            @Schema(example = "2026-12-01") @NotNull LocalDate allocatedOn,
            @Size(max = 500) String notes) { }

    @Schema(name = "AllocationResponse")
    public record AllocationResponse(
            Long id,
            Long equipmentId,
            String equipmentName,
            Long recoveryProjectId,
            Integer quantity,
            LocalDate allocatedOn,
            LocalDate returnedOn,
            AllocationStatus status,
            String notes,
            Instant createdAt,
            Instant updatedAt) { }
}
