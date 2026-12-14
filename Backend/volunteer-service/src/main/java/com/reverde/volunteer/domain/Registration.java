package com.reverde.volunteer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "registration", uniqueConstraints = @UniqueConstraint(columnNames = {"volunteer_id", "activity_id"}))
public class Registration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "volunteer_id", nullable = false)
    private Volunteer volunteer;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "activity_id", nullable = false)
    private Activity activity;
    @Column(nullable = false) private boolean attended;

    protected Registration() {}
    public Registration(Volunteer volunteer, Activity activity) { this.volunteer = volunteer; this.activity = activity; this.attended = false; }
    public void setAttended(boolean attended) { this.attended = attended; }
    public Long getId() { return id; }
    public Volunteer getVolunteer() { return volunteer; }
    public Activity getActivity() { return activity; }
    public boolean isAttended() { return attended; }
}
