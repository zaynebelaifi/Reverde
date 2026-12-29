package com.reverde.recovery.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Persisted inbox item received from the Incident service. */
@Entity
@Table(name = "incident_notifications")
public class IncidentNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;
    @Column(name = "incident_id", nullable = false)
    private Long incidentId;
    @Column(name = "forest_zone_id", nullable = false)
    private Long forestZoneId;
    @Column(name = "fire_date", nullable = false)
    private LocalDate fireDate;
    private Double latitude;
    private Double longitude;
    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt;
    @Column(name = "verified_by_id", length = 100)
    private String verifiedById;
    @Column(name = "verified_by_name", length = 200)
    private String verifiedByName;
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected IncidentNotification() { }

    public IncidentNotification(String eventId, Long incidentId, Long forestZoneId, LocalDate fireDate,
                                Double latitude, Double longitude, Instant verifiedAt,
                                String verifiedById, String verifiedByName, Instant receivedAt) {
        this.eventId = eventId;
        this.incidentId = incidentId;
        this.forestZoneId = forestZoneId;
        this.fireDate = fireDate;
        this.latitude = latitude;
        this.longitude = longitude;
        this.verifiedAt = verifiedAt;
        this.verifiedById = verifiedById;
        this.verifiedByName = verifiedByName;
        this.receivedAt = receivedAt;
    }

    public UUID getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getIncidentId() { return incidentId; }
    public Long getForestZoneId() { return forestZoneId; }
    public LocalDate getFireDate() { return fireDate; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public String getVerifiedById() { return verifiedById; }
    public String getVerifiedByName() { return verifiedByName; }
    public Instant getReceivedAt() { return receivedAt; }
}
