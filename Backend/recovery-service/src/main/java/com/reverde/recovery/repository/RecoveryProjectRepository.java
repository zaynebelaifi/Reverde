package com.reverde.recovery.repository;

import com.reverde.recovery.domain.RecoveryProject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RecoveryProjectRepository extends JpaRepository<RecoveryProject, UUID>,
    JpaSpecificationExecutor<RecoveryProject> {
    List<RecoveryProject> findAllByOrderByCreatedAtAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from RecoveryProject p where p.id = :id")
    Optional<RecoveryProject> findForReferenceRepair(@Param("id") UUID id);
}
