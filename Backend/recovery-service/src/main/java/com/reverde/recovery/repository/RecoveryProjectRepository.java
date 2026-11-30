package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryProject;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecoveryProjectRepository extends JpaRepository<RecoveryProject, UUID> {
    List<RecoveryProject> findAllByOrderByCreatedAtAsc();
}
