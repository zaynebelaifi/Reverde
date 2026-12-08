package com.reverde.resource.repository;

import com.reverde.resource.entity.RecoveryProjectRef;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecoveryProjectRefRepository extends JpaRepository<RecoveryProjectRef, UUID> {

    List<RecoveryProjectRef> findAllByOrderByAnnouncedAtDesc();
}
