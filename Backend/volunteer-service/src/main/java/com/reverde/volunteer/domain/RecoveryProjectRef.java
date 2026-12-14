package com.reverde.volunteer.domain;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Local copy of a recovery project announced by recovery-service (RecoveryProjectCreated). recovery-service stays the owner. */
@Entity
@Table(name = "recovery_project_ref")
public class RecoveryProjectRef {
    @Id private UUID id;
    @Column(nullable = false, length = 200) private String name;
    @Column(name = "incident_id", length = 100) private String incidentId;
    @Column(name = "announced_at", nullable = false) private Instant announcedAt;
    @Column(name = "received_at", nullable = false) private Instant receivedAt;

    protected RecoveryProjectRef() {}
    public RecoveryProjectRef(UUID id, String name, String incidentId, Instant announcedAt, Instant receivedAt) {
        this.id = id; this.name = name; this.incidentId = incidentId; this.announcedAt = announcedAt; this.receivedAt = receivedAt;
    }
    public void refresh(String name, String incidentId, Instant announcedAt, Instant receivedAt) {
        this.name = name; this.incidentId = incidentId; this.announcedAt = announcedAt; this.receivedAt = receivedAt;
    }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getIncidentId() { return incidentId; }
    public Instant getAnnouncedAt() { return announcedAt; }
    public Instant getReceivedAt() { return receivedAt; }
}
