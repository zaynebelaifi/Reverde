package com.reverde.incident.repository;

import com.reverde.incident.entity.DamageAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DamageAssessmentRepository
        extends JpaRepository<DamageAssessment, Long> {

    boolean existsByIncidentId(Long incidentId);

    List<DamageAssessment> findByIncidentId(Long incidentId);
}