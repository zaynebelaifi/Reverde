package com.reverde.recovery.domain;

import com.reverde.recovery.event.BiodiversityObservationApprovedEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "recovery_biodiversity_observations")
public class RecoveryBiodiversityObservation {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;
    @Column(name = "observation_id", nullable = false, unique = true)
    private Long observationId;
    @Column(name = "forest_zone_id", nullable = false)
    private Long forestZoneId;
    @Column(name = "species_id", nullable = false)
    private Long speciesId;
    @Column(name = "observed_at", nullable = false)
    private LocalDateTime observedAt;
    @Column(name = "approved_at", nullable = false)
    private Instant approvedAt;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected RecoveryBiodiversityObservation() { }

    public RecoveryBiodiversityObservation(BiodiversityObservationApprovedEvent event, Instant receivedAt) {
        this.eventId = event.eventId();
        this.observationId = event.observationId();
        this.forestZoneId = event.forestZoneId();
        this.speciesId = event.speciesId();
        this.observedAt = event.observedAt();
        this.approvedAt = event.occurredAt();
        this.receivedAt = receivedAt;
    }

    public UUID getId() { return id; }
    public Long getObservationId() { return observationId; }
    public Long getForestZoneId() { return forestZoneId; }
    public Long getSpeciesId() { return speciesId; }
    public LocalDateTime getObservedAt() { return observedAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public Instant getReceivedAt() { return receivedAt; }
}
