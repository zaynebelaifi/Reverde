package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryBiodiversityObservation;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecoveryBiodiversityObservationRepository extends JpaRepository<RecoveryBiodiversityObservation, UUID> {
    boolean existsByEventId(String eventId);
    boolean existsByObservationId(Long observationId);
    Page<RecoveryBiodiversityObservation> findByForestZoneId(Long forestZoneId, Pageable pageable);
}
