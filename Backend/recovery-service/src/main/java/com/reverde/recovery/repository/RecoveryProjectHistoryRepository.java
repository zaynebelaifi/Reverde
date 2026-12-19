package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryProjectHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecoveryProjectHistoryRepository extends JpaRepository<RecoveryProjectHistory, UUID> {
    List<RecoveryProjectHistory> findByProjectIdOrderByOccurredAtAsc(UUID projectId);
    boolean existsByProjectId(UUID projectId);
}
