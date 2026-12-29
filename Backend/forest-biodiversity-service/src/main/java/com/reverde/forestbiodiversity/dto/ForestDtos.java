package com.reverde.forestbiodiversity.dto;

import java.time.LocalDateTime;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ForestDtos {
    private ForestDtos() {}

    public record ZoneRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 100) String governorate,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude) { }
    public record ZoneResponse(Long id, String name, String governorate, Double latitude, Double longitude) { }

    public record SpeciesRequest(
        @NotBlank @Size(max = 120) String commonName,
        @NotBlank @Size(max = 160) String scientificName,
        @NotBlank @Size(max = 60) String type) { }
    public record SpeciesResponse(Long id, String commonName, String scientificName, String type) { }
    public record ForestSpeciesResponse(Long id, Long forestZoneId, Long speciesId, String commonName,
                                        String scientificName, String type) { }
    public record SpeciesLinkRequest(@NotNull Long speciesId) { }

    public record ObservationRequest(@NotNull Long forestZoneId, @NotNull Long speciesId,
        @NotNull LocalDateTime observedAt, @Size(max = 1000) String notes) { }
    public record ObservationResponse(Long id, Long forestZoneId, String forestZoneName, Long speciesId,
        String speciesCommonName, String speciesScientificName, LocalDateTime observedAt, String notes,
        String submittedBy, String reviewStatus) { }
    public record ObservationReviewRequest(@NotBlank String status) { }
}
