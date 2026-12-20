package com.reverde.recovery.repository;

import com.reverde.recovery.domain.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxDeliveryService {
    private final OutboxEventRepository events;

    public OutboxDeliveryService(OutboxEventRepository events) { this.events = events; }

    @Transactional(readOnly = true)
    public List<OutboxEvent> findDue() {
        return events.findTop25ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            "PENDING", Instant.now(), PageRequest.of(0, 25));
    }

    @Transactional
    public void markPublished(UUID id) {
        events.findById(id).ifPresent(event -> {
            event.markPublished(Instant.now());
            events.save(event);
        });
    }

    @Transactional
    public void scheduleRetry(UUID id, String error) {
        events.findById(id).ifPresent(event -> {
            int nextAttempt = event.getAttemptCount() + 1;
            long delaySeconds = Math.min(3600L, 1L << Math.min(nextAttempt, 12));
            event.scheduleRetry(Instant.now().plusSeconds(delaySeconds), error);
            events.save(event);
        });
    }
}
