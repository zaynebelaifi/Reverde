package com.reverde.volunteer.domain;

import java.time.LocalDate;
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
    @Column(name = "recovery_project_id") private Long recoveryProjectId;
    @Column(nullable = false, length = 160) private String name;
    @Column(name = "activity_date", nullable = false) private LocalDate date;

    protected Activity() {}
    public Activity(Long recoveryProjectId, String name, LocalDate date) { this.recoveryProjectId = recoveryProjectId; this.name = name; this.date = date; }
    public void update(Long recoveryProjectId, String name, LocalDate date) { this.recoveryProjectId = recoveryProjectId; this.name = name; this.date = date; }
    public Long getId() { return id; }
    public Long getRecoveryProjectId() { return recoveryProjectId; }
    public String getName() { return name; }
    public LocalDate getDate() { return date; }
}
