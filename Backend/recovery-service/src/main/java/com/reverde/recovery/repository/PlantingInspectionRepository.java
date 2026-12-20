package com.reverde.recovery.repository;

import com.reverde.recovery.domain.PlantingInspection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlantingInspectionRepository extends JpaRepository<PlantingInspection, UUID> {
    List<PlantingInspection> findByPlantingRecord_IdOrderByInspectedOnDescCreatedAtDesc(UUID plantingRecordId);
    List<PlantingInspection> findByPlantingRecord_Project_IdOrderByInspectedOnDescCreatedAtDesc(UUID projectId);
}
