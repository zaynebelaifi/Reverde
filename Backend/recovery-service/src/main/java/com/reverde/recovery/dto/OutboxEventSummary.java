package com.reverde.recovery.dto;

import com.reverde.recovery.domain.OutboxEvent;
import java.time.Instant;

/** Publication state only. Broker confirmation does not imply consumer processing. */
public record OutboxEventSummary(String eventId, String eventType, String routingKey,
                                 String status, int retryCount, Instant createdAt,
                                 Instant publishedAt, Instant nextAttemptAt) {
    public static OutboxEventSummary from(OutboxEvent event) {
        return new OutboxEventSummary(event.getEventId(), event.getEventType(), event.getRoutingKey(),
            event.getStatus(), event.getAttemptCount(), event.getCreatedAt(), event.getPublishedAt(),
            "PENDING".equals(event.getStatus()) ? event.getNextAttemptAt() : null);
    }
}
