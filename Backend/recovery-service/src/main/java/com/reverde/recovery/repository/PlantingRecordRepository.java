package com.reverde.recovery.repository;

import com.reverde.recovery.domain.PlantingRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlantingRecordRepository extends JpaRepository<PlantingRecord, UUID> {
    List<PlantingRecord> findByProject_IdOrderByPlantedOnAsc(UUID projectId);
}
