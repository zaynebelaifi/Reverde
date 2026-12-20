package com.reverde.recovery.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Append-only project audit record. projectId intentionally has no FK so delete history is retained. */
@Entity
@Table(name = "recovery_project_history")
public class RecoveryProjectHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 30)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private ProjectStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private ProjectStatus newStatus;

    @Column(columnDefinition = "text")
    private String details;

    @Column(name = "actor_id", length = 100)
    private String actorId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected RecoveryProjectHistory() { }

    public RecoveryProjectHistory(UUID projectId, String action, ProjectStatus previousStatus,
                                  ProjectStatus newStatus, String details, String actorId, Instant occurredAt) {
        this.projectId = projectId;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.details = details;
        this.actorId = actorId;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public String getAction() { return action; }
    public ProjectStatus getPreviousStatus() { return previousStatus; }
    public ProjectStatus getNewStatus() { return newStatus; }
    public String getDetails() { return details; }
    public String getActorId() { return actorId; }
    public Instant getOccurredAt() { return occurredAt; }
}
