package com.reverde.recovery.repository;

import com.reverde.recovery.domain.PlantingRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Optional;

public interface PlantingRecordRepository extends JpaRepository<PlantingRecord, UUID>,
    JpaSpecificationExecutor<PlantingRecord> {
    List<PlantingRecord> findByProject_IdOrderByPlantedOnAsc(UUID projectId);
    Optional<PlantingRecord> findByIdAndProject_Id(UUID id, UUID projectId);
}
