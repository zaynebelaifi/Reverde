package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.domain.event.RecoveryProjectCreated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Separate transactional writer allows the outbound event to be sent only after the DB commit. */
@Component
public class RecoveryProjectWriter {
    private final RecoveryProjectRepository projects;
    private final ApplicationEventPublisher events;

    public RecoveryProjectWriter(RecoveryProjectRepository projects, ApplicationEventPublisher events) {
        this.projects = projects;
        this.events = events;
    }

    @Transactional
    public RecoveryProject saveAndPublishCreated(RecoveryProject project) {
        RecoveryProject saved = projects.save(project);
        events.publishEvent(RecoveryProjectCreated.from(saved));
        return saved;
    }
}
