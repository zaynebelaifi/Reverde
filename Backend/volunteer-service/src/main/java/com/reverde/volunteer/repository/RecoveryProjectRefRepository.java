package com.reverde.volunteer.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.volunteer.domain.RecoveryProjectRef;

public interface RecoveryProjectRefRepository extends JpaRepository<RecoveryProjectRef, UUID> {
    List<RecoveryProjectRef> findAllByOrderByAnnouncedAtDesc();
}
