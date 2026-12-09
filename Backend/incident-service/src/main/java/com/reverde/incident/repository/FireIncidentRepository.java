package com.reverde.incident.repository;

import com.reverde.incident.entity.FireIncident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FireIncidentRepository extends JpaRepository<FireIncident, Long>, JpaSpecificationExecutor<FireIncident> {
}
