package com.reverde.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Request and response bodies for resource categories. */
public final class CategoryDtos {

    private CategoryDtos() { }

    @Schema(name = "CategoryRequest")
    public record CategoryRequest(
            @Schema(example = "Fire suppression")
            @NotBlank @Size(max = 100) String name,
            @Schema(example = "Hoses, pumps, extinguishers and water tanks")
            @Size(max = 500) String description) { }

    @Schema(name = "CategoryResponse")
    public record CategoryResponse(
            Long id,
            String name,
            String description,
            long equipmentCount,
            Instant createdAt,
            Instant updatedAt) { }
}
