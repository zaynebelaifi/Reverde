package com.reverde.volunteer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "volunteer")
public class Volunteer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120) private String name;
    @Column(nullable = false, unique = true, length = 254) private String email;
    @Column(nullable = false, length = 30) private String availability;
    @Column(name = "keycloak_subject", unique = true, length = 80) private String keycloakSubject;

    protected Volunteer() {}
    public Volunteer(String name, String email, String availability) { this.name = name; this.email = email; this.availability = availability; }
    public Volunteer(String name, String email, String availability, String keycloakSubject) {
        this.name = name; this.email = email; this.availability = availability; this.keycloakSubject = keycloakSubject;
    }
    public void update(String name, String email, String availability) { this.name = name; this.email = email; this.availability = availability; }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getAvailability() { return availability; }
    public String getKeycloakSubject() { return keycloakSubject; }
}
