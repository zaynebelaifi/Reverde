package com.reverde.incident.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "incident_events")
@Schema(description = "A step in the history of an incident")
public class IncidentEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Event id", example = "1")
    private Long id;

    @Column(name = "incident_id", nullable = false)
    @Schema(description = "Incident id", example = "25")
    private Long incidentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    @Schema(description = "What happened", example = "VERIFIED")
    private IncidentEventType type;

    @Column(name = "occurred_at", nullable = false)
    @Schema(description = "When it happened, in UTC", example = "2026-12-28T14:20:00Z")
    private Instant occurredAt;

    @Column(name = "actor_id", length = 64)
    @Schema(description = "Keycloak id of the person")
    private String actorId;

    @Column(name = "actor_name", length = 100)
    @Schema(description = "Name of the person", example = "Lily")
    private String actorName;

    @Column(name = "actor_role", nullable = false, length = 16)
    @Schema(description = "Role of the person", example = "OFFICER")
    private String actorRole;

    @Column(name = "details", length = 500)
    @Schema(description = "More information, if any")
    private String details;

    protected IncidentEvent() {
    }

    public IncidentEvent(Long incidentId, IncidentEventType type, Instant occurredAt, String actorId,
                         String actorName, String actorRole, String details) {
        this.incidentId = incidentId;
        this.type = type;
        this.occurredAt = occurredAt;
        this.actorId = actorId;
        this.actorName = actorName;
        this.actorRole = actorRole;
        this.details = details;
    }

    public Long getId() { return id; }
    public Long getIncidentId() { return incidentId; }
    public IncidentEventType getType() { return type; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getActorId() { return actorId; }
    public String getActorName() { return actorName; }
    public String getActorRole() { return actorRole; }
    public String getDetails() { return details; }
}
