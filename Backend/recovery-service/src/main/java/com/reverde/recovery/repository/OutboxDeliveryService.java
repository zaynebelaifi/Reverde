package com.reverde.recovery.repository;

import com.reverde.recovery.domain.OutboxEvent;
import com.reverde.recovery.dto.OutboxEventSummary;
import com.reverde.recovery.dto.PageResult;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutboxDeliveryService {
    private final OutboxEventRepository events;

    public OutboxDeliveryService(OutboxEventRepository events) { this.events = events; }

    @Transactional(readOnly = true)
    public List<OutboxEventSummary> latest(int limit) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be between 1 and 100.");
        }
        var page = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return events.findAll(page).stream().map(OutboxEventSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public PageResult<OutboxEventSummary> page(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must be nonnegative and size must be between 1 and 100.");
        }
        var request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResult.from(events.findAll(request).map(OutboxEventSummary::from));
    }

    @Transactional(readOnly = true)
    public List<OutboxEvent> findDue() {
        return events.findTop25ByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
            "PENDING", Instant.now(), PageRequest.of(0, 25));
    }

    @Transactional
    public void markPublished(UUID id) {
        events.findById(id).ifPresent(event -> {
            event.markPublished(Instant.now());
            events.save(event);
        });
    }

    @Transactional
    public void scheduleRetry(UUID id, String error) {
        events.findById(id).ifPresent(event -> {
            int nextAttempt = event.getAttemptCount() + 1;
            long delaySeconds = Math.min(3600L, 1L << Math.min(nextAttempt, 12));
            event.scheduleRetry(Instant.now().plusSeconds(delaySeconds), error);
            events.save(event);
        });
    }
}
