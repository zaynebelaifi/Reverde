package com.reverde.incident.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends incident events to RabbitMQ only after the incident database transaction commits, so a change that
 * fails is never announced. If RabbitMQ is down the change still succeeds; the event is logged as not sent.
 */
@Component
public class IncidentEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(IncidentEventPublisher.class);
    private final ObjectProvider<RabbitTemplate> rabbitTemplates;
    private final boolean enabled;
    private final String exchange;
    private final String verifiedRoutingKey;

    public IncidentEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplates,
                                  @Value("${reverde.events.enabled:true}") boolean enabled,
                                  @Value("${reverde.events.exchange:reverde.events}") String exchange,
                                  @Value("${reverde.events.verified-routing-key:incident.verified}") String verifiedRoutingKey) {
        this.rabbitTemplates = rabbitTemplates;
        this.enabled = enabled;
        this.exchange = exchange;
        this.verifiedRoutingKey = verifiedRoutingKey;
    }

    @TransactionalEventListener
    public void onIncidentVerified(IncidentVerified event) {
        if (!enabled) {
            log.info("[events disabled] {} -> {}", verifiedRoutingKey, event);
            return;
        }
        try {
            RabbitTemplate template = rabbitTemplates.getIfAvailable();
            if (template == null) {
                log.warn("RabbitTemplate unavailable; IncidentVerified {} was not published", event.eventId());
                return;
            }
            template.convertAndSend(exchange, verifiedRoutingKey, event);
            log.info("Published {} for incident {} ({}) to {}", verifiedRoutingKey, event.incidentId(), event.eventId(), exchange);
        } catch (AmqpException exception) {
            // The verification is already saved; do not turn it into a failed HTTP response.
            log.error("Could not publish IncidentVerified {} for incident {}: {}", event.eventId(), event.incidentId(), exception.getMessage());
        }
    }
}
