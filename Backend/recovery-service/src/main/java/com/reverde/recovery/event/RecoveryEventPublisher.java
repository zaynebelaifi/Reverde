package com.reverde.recovery.event;

import com.reverde.recovery.domain.event.RecoveryProjectCreated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Emits project-created events after the Recovery database transaction commits. */
@Component
public class RecoveryEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(RecoveryEventPublisher.class);
    private final ObjectProvider<RabbitTemplate> rabbitTemplates;
    private final boolean enabled;
    private final String exchange;
    private final String routingKey;

    public RecoveryEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplates,
                                  @Value("${reverde.events.enabled:true}") boolean enabled,
                                  @Value("${reverde.events.exchange:reverde.events}") String exchange,
                                  @Value("${reverde.events.project-created-routing-key:recovery.project.created}") String routingKey) {
        this.rabbitTemplates = rabbitTemplates;
        this.enabled = enabled;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    @TransactionalEventListener
    public void onRecoveryProjectCreated(RecoveryProjectCreated event) {
        if (!enabled) {
            log.info("[events disabled] {} -> {}", routingKey, event);
            return;
        }
        try {
            RabbitTemplate template = rabbitTemplates.getIfAvailable();
            if (template == null) {
                log.warn("RabbitTemplate unavailable; RecoveryProjectCreated {} was not published", event.eventId());
                return;
            }
            template.convertAndSend(exchange, routingKey, event);
            log.info("Published {} ({}) to {}", routingKey, event.eventId(), exchange);
        } catch (AmqpException exception) {
            // The database commit already succeeded; do not convert it into a failed HTTP response.
            log.error("Could not publish RecoveryProjectCreated {}: {}", event.eventId(), exception.getMessage());
        }
    }
}
