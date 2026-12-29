package com.reverde.volunteer.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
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
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Pattern(regexp = "AVAILABLE|LIMITED|UNAVAILABLE", message = "availability must be AVAILABLE, LIMITED, or UNAVAILABLE") String availability) { }
    public record VolunteerResponse(Long id, String name, String email, String availability) { }

    public record ActivityRequest(UUID recoveryProjectId, @NotBlank @Size(max = 160) String name,
        @NotNull LocalDate date, @Size(max = 240) String location,
        @Min(0) Integer capacity) { }
    public record ActivityResponse(Long id, UUID recoveryProjectId, String name, LocalDate date, String location,
        int capacity, long enrolledCount, long remainingPlaces) { }

    public record RegistrationRequest(@NotNull @Positive Long volunteerId, @NotNull @Positive Long activityId) { }
    public record EnrollmentRequest(@NotNull @Positive Long activityId) { }
    public record VolunteerJoinRequest(
        @NotBlank @Pattern(regexp = "AVAILABLE|LIMITED|UNAVAILABLE", message = "availability must be AVAILABLE, LIMITED, or UNAVAILABLE") String availability) { }
    public record RegistrationUpdate(@NotNull Boolean attended) { }
    public record RegistrationResponse(Long id, Long volunteerId, String volunteerName, Long activityId,
        String activityName, UUID recoveryProjectId, LocalDate activityDate, boolean attended) { }

    /** Recovery project received from recovery-service through the RecoveryProjectCreated event. */
    public record RecoveryProjectRefResponse(UUID id, String name, String incidentId, Instant announcedAt, Instant receivedAt) { }
}
