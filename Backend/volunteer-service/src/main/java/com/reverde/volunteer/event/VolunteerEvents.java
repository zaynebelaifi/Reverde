package com.reverde.volunteer.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Event contracts exchanged with recovery-service through RabbitMQ (topic exchange reverde.events).
 * See documentation/contracts/volunteer-recovery-contract.md.
 */
public final class VolunteerEvents {
    private VolunteerEvents() {}

    /** Published by volunteer-service after a registration to an activity linked to a project. Key volunteer.registered. */
    public record VolunteerRegistered(String eventId, String type, Instant occurredAt, Long registrationId,
                                      Long volunteerId, Long activityId, UUID recoveryProjectId) {
        public static VolunteerRegistered of(Long registrationId, Long volunteerId, Long activityId, UUID recoveryProjectId) {
            return new VolunteerRegistered(UUID.randomUUID().toString(), "VolunteerRegistered", Instant.now(),
                registrationId, volunteerId, activityId, recoveryProjectId);
        }
    }

    /** Published by recovery-service (key recovery.project.created), consumed from volunteers.recovery-project-created. */
    public record RecoveryProjectCreated(String eventId, String type, Instant occurredAt, UUID recoveryProjectId,
                                         String incidentId, String name) { }
}
