package com.reverde.recovery.event;

import com.reverde.recovery.service.IncidentNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Consumes Incident's verified event and stores it in Recovery's notification inbox. */
@Component
@ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
public class IncidentVerifiedListener {
    private static final Logger log = LoggerFactory.getLogger(IncidentVerifiedListener.class);
    private final IncidentNotificationService notifications;

    public IncidentVerifiedListener(IncidentNotificationService notifications) {
        this.notifications = notifications;
    }

    @RabbitListener(queues = "${reverde.events.incident-verified-queue:recovery.incident-verified}")
    public void onIncidentVerified(IncidentVerifiedEvent event) {
        notifications.receive(event);
        log.info("Received IncidentVerified event {} for incident {}", event.eventId(), event.incidentId());
    }
}
