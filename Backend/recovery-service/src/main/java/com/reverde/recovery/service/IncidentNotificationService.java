package com.reverde.recovery.service;

import com.reverde.recovery.domain.IncidentNotification;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.event.IncidentVerifiedEvent;
import com.reverde.recovery.repository.IncidentNotificationRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentNotificationService {
    private final IncidentNotificationRepository notifications;

    public IncidentNotificationService(IncidentNotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public void receive(IncidentVerifiedEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank()
            || !"IncidentVerified".equals(event.type()) || event.occurredAt() == null
            || event.incidentId() == null || event.incidentId() <= 0
            || event.forestZoneId() == null || event.forestZoneId() <= 0
            || event.fireDate() == null || invalidCoordinate(event.latitude(), -90, 90)
            || invalidCoordinate(event.longitude(), -180, 180)) {
            throw new AmqpRejectAndDontRequeueException("Invalid IncidentVerified event payload.");
        }
        if (notifications.existsByEventId(event.eventId())) return;
        notifications.save(new IncidentNotification(event.eventId(), event.incidentId(), event.forestZoneId(),
            event.fireDate(), event.latitude(), event.longitude(), event.occurredAt(), event.verifiedById(),
            event.verifiedByName(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<IncidentNotification> latest(int limit) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be between 1 and 100.");
        }
        return notifications.findAllByOrderByVerifiedAtDesc(PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    public PageResult<IncidentNotification> page(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must be nonnegative and size must be between 1 and 100.");
        }
        var request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt", "id"));
        return PageResult.from(notifications.findAll(request));
    }

    private static boolean invalidCoordinate(Double value, double min, double max) {
        return value != null && (!Double.isFinite(value) || value < min || value > max);
    }
}
