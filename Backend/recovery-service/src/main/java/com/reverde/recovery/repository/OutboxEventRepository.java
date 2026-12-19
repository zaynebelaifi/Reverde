package com.reverde.recovery.repository;

import com.reverde.recovery.domain.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findTop25ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
        String status, Instant now, Pageable pageable);
}
