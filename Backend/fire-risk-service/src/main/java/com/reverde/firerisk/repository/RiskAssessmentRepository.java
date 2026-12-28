package com.reverde.firerisk.repository;

import com.reverde.firerisk.entity.RiskAssessment;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {
    Optional<RiskAssessment> findFirstByForestZoneIdOrderByAssessedAtDescIdDesc(Long forestZoneId);

    /** The assessment calculated from a weather record, so calculating again updates it instead of adding a duplicate. */
    Optional<RiskAssessment> findFirstByWeatherRecordId(Long weatherRecordId);

    long countByWeatherRecordId(Long weatherRecordId);
}