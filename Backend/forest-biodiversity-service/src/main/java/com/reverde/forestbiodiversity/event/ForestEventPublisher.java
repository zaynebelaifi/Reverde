package com.reverde.forestbiodiversity.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ForestEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(ForestEventPublisher.class);
    private final ObjectProvider<RabbitTemplate> rabbitTemplates;
    private final boolean enabled;
    private final String exchange;
    private final String approvedRoutingKey;

    public ForestEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplates,
                                @Value("${reverde.events.enabled:true}") boolean enabled,
                                @Value("${reverde.events.exchange:reverde.events}") String exchange,
                                @Value("${reverde.events.observation-approved-routing-key:forest.observation.approved}") String approvedRoutingKey) {
        this.rabbitTemplates = rabbitTemplates;
        this.enabled = enabled;
        this.exchange = exchange;
        this.approvedRoutingKey = approvedRoutingKey;
    }

    @TransactionalEventListener
    public void onObservationApproved(BiodiversityObservationApproved event) {
        if (!enabled) {
            log.info("[events disabled] {} -> {}", approvedRoutingKey, event);
            return;
        }
        try {
            RabbitTemplate template = rabbitTemplates.getIfAvailable();
            if (template == null) {
                log.warn("RabbitTemplate unavailable; {} was not published", event.eventId());
                return;
            }
            template.convertAndSend(exchange, approvedRoutingKey, event);
            log.info("Published {} for observation {} ({}) to {}", approvedRoutingKey,
                event.observationId(), event.eventId(), exchange);
        } catch (AmqpException exception) {
            log.error("Could not publish BiodiversityObservationApproved {} for observation {}: {}",
                event.eventId(), event.observationId(), exception.getMessage());
        }
    }
}
