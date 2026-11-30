package com.reverde.forestbiodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.forestbiodiversity.domain.ForestZone;

public interface ForestZoneRepository extends JpaRepository<ForestZone, Long> {
    boolean existsByNameIgnoreCaseAndGovernorateIgnoreCase(String name, String governorate);
}
