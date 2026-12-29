package com.reverde.volunteer.domain;

import java.time.LocalDate;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "activity")
public class Activity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Id of a RecoveryProject in recovery-service (UUID, no foreign key: another database). */
    @Column(name = "recovery_project_id") private UUID recoveryProjectId;
    @Column(nullable = false, length = 160) private String name;
    @Column(name = "activity_date", nullable = false) private LocalDate date;
    @Column(nullable = false, length = 240) private String location;
    @Column(nullable = false) private int capacity;

    protected Activity() {}
    public Activity(UUID recoveryProjectId, String name, LocalDate date, String location, int capacity) {
        this.recoveryProjectId = recoveryProjectId; this.name = name; this.date = date; this.location = location; this.capacity = capacity;
    }
    public void update(UUID recoveryProjectId, String name, LocalDate date, String location, int capacity) {
        this.recoveryProjectId = recoveryProjectId; this.name = name; this.date = date; this.location = location; this.capacity = capacity;
    }
    public Long getId() { return id; }
    public UUID getRecoveryProjectId() { return recoveryProjectId; }
    public String getName() { return name; }
    public LocalDate getDate() { return date; }
    public String getLocation() { return location; }
    public int getCapacity() { return capacity; }
}
