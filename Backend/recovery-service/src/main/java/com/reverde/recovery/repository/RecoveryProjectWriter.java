package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.domain.OutboxEvent;
import com.reverde.recovery.domain.RecoveryProjectHistory;
import com.reverde.recovery.domain.event.RecoveryProjectCreated;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Separate transactional writer allows the outbound event to be sent only after the DB commit. */
@Component
public class RecoveryProjectWriter {
    private final RecoveryProjectRepository projects;
    private final RecoveryProjectHistoryRepository history;
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;
    private final String routingKey;

    public RecoveryProjectWriter(RecoveryProjectRepository projects, RecoveryProjectHistoryRepository history,
                                 OutboxEventRepository outbox, ObjectMapper json,
                                 @Value("${reverde.events.project-created-routing-key:recovery.project.created}") String routingKey) {
        this.projects = projects;
        this.history = history;
        this.outbox = outbox;
        this.json = json;
        this.routingKey = routingKey;
    }

    @Transactional
    public RecoveryProject saveAndPublishCreated(RecoveryProject project, String actorId) {
        RecoveryProject saved = projects.save(project);
        Instant now = Instant.now();
        history.save(new RecoveryProjectHistory(saved.getId(), "CREATED", null, saved.getStatus(),
            "Recovery project created.", actorId, now));
        RecoveryProjectCreated event = RecoveryProjectCreated.from(saved);
        try {
            outbox.save(new OutboxEvent(event.eventId(), event.type(), routingKey, json.writeValueAsString(event), now));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize RecoveryProjectCreated for the outbox.", exception);
        }
        return saved;
    }
}
