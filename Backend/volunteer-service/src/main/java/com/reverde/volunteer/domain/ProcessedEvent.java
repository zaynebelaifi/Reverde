package com.reverde.volunteer.domain;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An event id already handled: RabbitMQ may deliver a message twice, it is applied once. */
@Entity
@Table(name = "processed_event")
public class ProcessedEvent {
    @Id @Column(name = "event_id", length = 64) private String eventId;
    @Column(name = "event_type", nullable = false, length = 60) private String eventType;
    @Column(name = "processed_at", nullable = false) private Instant processedAt;

    protected ProcessedEvent() {}
    public ProcessedEvent(String eventId, String eventType, Instant processedAt) {
        this.eventId = eventId; this.eventType = eventType; this.processedAt = processedAt;
    }
    public String getEventId() { return eventId; }
}
