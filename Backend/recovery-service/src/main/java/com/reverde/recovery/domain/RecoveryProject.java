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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "recovery_projects")
public class RecoveryProject {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "incident_id", nullable = false, length = 100)
    private String incidentId;

    @Column(name = "forest_zone_id", nullable = false, length = 100)
    private String forestZoneId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProjectStatus status;

    @Column(name = "planned_start_date", nullable = false)
    private LocalDate plannedStartDate;

    @Column(name = "target_completion_date", nullable = false)
    private LocalDate targetCompletionDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RecoveryProject() {}

    public RecoveryProject(String incidentId, String forestZoneId, String name, String description,
                           ProjectStatus status, LocalDate plannedStartDate, LocalDate targetCompletionDate,
                           Instant createdAt, Instant updatedAt) {
        this.incidentId = incidentId;
        this.forestZoneId = forestZoneId;
        this.name = name;
        this.description = description;
        this.status = status;
        this.plannedStartDate = plannedStartDate;
        this.targetCompletionDate = targetCompletionDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getIncidentId() { return incidentId; }
    public String getForestZoneId() { return forestZoneId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public ProjectStatus getStatus() { return status; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public LocalDate getTargetCompletionDate() { return targetCompletionDate; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void changeStatus(ProjectStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public void repairIncidentReference(String incidentId, String forestZoneId) {
        this.incidentId = incidentId;
        this.forestZoneId = forestZoneId;
        this.updatedAt = Instant.now();
    }

    public void updateDetails(String name, String description, LocalDate plannedStartDate,
                              LocalDate targetCompletionDate) {
        this.name = name;
        this.description = description;
        this.plannedStartDate = plannedStartDate;
        this.targetCompletionDate = targetCompletionDate;
        this.updatedAt = Instant.now();
    }
}
