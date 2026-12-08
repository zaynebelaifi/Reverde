package com.reverde.recovery.domain.event;

import com.reverde.recovery.domain.RecoveryProject;
import java.time.Instant;
import java.util.UUID;

/** Shared event schema consumed by Resource and Volunteer read models. */
public record RecoveryProjectCreated(String eventId, String type, Instant occurredAt,
                                     UUID recoveryProjectId, String incidentId, String name) {
    public static RecoveryProjectCreated from(RecoveryProject project) {
        return new RecoveryProjectCreated(UUID.randomUUID().toString(), "RecoveryProjectCreated",
            Instant.now(), project.getId(), project.getIncidentId(), project.getName());
    }
}
