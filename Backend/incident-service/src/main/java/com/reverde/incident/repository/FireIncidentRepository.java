package com.reverde.incident.repository;

import com.reverde.incident.entity.FireIncident;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FireIncidentRepository extends JpaRepository<FireIncident, Long> {
}
