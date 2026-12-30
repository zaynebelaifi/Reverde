package com.reverde.volunteer.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class VolunteerDtos {
    private VolunteerDtos() {}
    public record VolunteerRequest(
        @Schema(example = "Amira Ben Salem") @NotBlank @Size(max = 120) String name,
        @Schema(example = "amira.bensalem@example.tn") @NotBlank @Email @Size(max = 254) String email,
        @Schema(example = "AVAILABLE", allowableValues = {"AVAILABLE", "LIMITED", "UNAVAILABLE"})
        @NotBlank @Pattern(regexp = "AVAILABLE|LIMITED|UNAVAILABLE", message = "availability must be AVAILABLE, LIMITED, or UNAVAILABLE") String availability) { }
    public record VolunteerResponse(Long id, String name, String email, String availability) { }

    public record ActivityRequest(
        @Schema(description = "Optional RecoveryProject.id (UUID) owned by recovery-service", nullable = true,
            example = "3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11") UUID recoveryProjectId,
        @Schema(example = "Aïn Draham seedling day") @NotBlank @Size(max = 160) String name,
        @Schema(example = "2027-02-14") @NotNull LocalDate date,
        @Schema(example = "Aïn Draham forest entrance") @Size(max = 240) String location,
        @Schema(description = "Places available. Empty or 0 keeps the current value (20 for a new activity)", example = "20")
        @Min(0) Integer capacity) { }
    public record ActivityResponse(Long id, UUID recoveryProjectId, String name, LocalDate date, String location,
        int capacity, long enrolledCount, long remainingPlaces) { }

    public record RegistrationRequest(@Schema(example = "1") @NotNull @Positive Long volunteerId, @Schema(example = "1") @NotNull @Positive Long activityId) { }
    public record EnrollmentRequest(@Schema(example = "1") @NotNull @Positive Long activityId) { }
    public record VolunteerJoinRequest(
        @Schema(example = "AVAILABLE", allowableValues = {"AVAILABLE", "LIMITED", "UNAVAILABLE"})
        @NotBlank @Pattern(regexp = "AVAILABLE|LIMITED|UNAVAILABLE", message = "availability must be AVAILABLE, LIMITED, or UNAVAILABLE") String availability) { }
    public record RegistrationUpdate(@Schema(example = "true") @NotNull Boolean attended) { }
    public record RegistrationResponse(Long id, Long volunteerId, String volunteerName, Long activityId,
        String activityName, UUID recoveryProjectId, LocalDate activityDate, boolean attended) { }

    /** Recovery project received from recovery-service through the RecoveryProjectCreated event. */
    public record RecoveryProjectRefResponse(UUID id, String name, String incidentId, Instant announcedAt, Instant receivedAt) { }
}
