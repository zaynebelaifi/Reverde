package com.reverde.resource.service;

import com.reverde.resource.dto.RecoveryProjectDtos.RecoveryProjectRefResponse;
import com.reverde.resource.entity.ProcessedEvent;
import com.reverde.resource.entity.RecoveryProjectRef;
import com.reverde.resource.event.ResourceEvents.RecoveryProjectCreated;
import com.reverde.resource.repository.ProcessedEventRepository;
import com.reverde.resource.repository.RecoveryProjectRefRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the local copy of recovery projects announced by recovery-service (asynchronous side). */
@Service
@Transactional(readOnly = true)
public class RecoveryProjectRefService {

    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectRefService.class);

    private final RecoveryProjectRefRepository projects;
    private final ProcessedEventRepository processedEvents;

    public RecoveryProjectRefService(RecoveryProjectRefRepository projects, ProcessedEventRepository processedEvents) {
        this.projects = projects;
        this.processedEvents = processedEvents;
    }

    /**
     * Applies one RecoveryProjectCreated event. The project row and the processed event id are saved in the
     * same transaction, so a redelivered message is recognised and skipped.
     *
     * @return false if this event was already processed
     */
    @Transactional
    public boolean record(RecoveryProjectCreated event) {
        if (processedEvents.existsById(event.eventId())) {
            log.info("RecoveryProjectCreated {} already processed, skipped", event.eventId());
            return false;
        }
        Instant now = Instant.now();
        Instant announcedAt = event.occurredAt() != null ? event.occurredAt() : now;
        projects.findById(event.recoveryProjectId()).ifPresentOrElse(
                existing -> existing.refresh(event.name(), event.incidentId(), announcedAt, now),
                () -> projects.save(new RecoveryProjectRef(event.recoveryProjectId(), event.name(),
                        event.incidentId(), announcedAt, now)));
        processedEvents.save(new ProcessedEvent(event.eventId(), "RecoveryProjectCreated", now));
        log.info("Recovery project {} ({}) received from recovery-service", event.recoveryProjectId(), event.name());
        return true;
    }

    public List<RecoveryProjectRefResponse> findAll() {
        return projects.findAllByOrderByAnnouncedAtDesc().stream()
                .map(p -> new RecoveryProjectRefResponse(p.getId(), p.getName(), p.getIncidentId(),
                        p.getAnnouncedAt(), p.getReceivedAt()))
                .toList();
    }
}
