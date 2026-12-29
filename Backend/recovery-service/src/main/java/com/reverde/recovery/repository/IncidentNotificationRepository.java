package com.reverde.recovery.repository;

import com.reverde.recovery.domain.IncidentNotification;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentNotificationRepository extends JpaRepository<IncidentNotification, UUID> {
    boolean existsByEventId(String eventId);
    List<IncidentNotification> findAllByOrderByVerifiedAtDesc(Pageable pageable);
}
