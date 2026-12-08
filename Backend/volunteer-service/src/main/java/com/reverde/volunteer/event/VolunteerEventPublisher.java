package com.reverde.volunteer.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.reverde.volunteer.event.VolunteerEvents.VolunteerRegistered;

/**
 * Sends VolunteerRegistered to RabbitMQ only AFTER the registration is committed,
 * so consumers never hear about a registration that was rolled back.
 * With reverde.events.enabled=false the events are only logged.
 */
@Component
public class VolunteerEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(VolunteerEventPublisher.class);

    private final ObjectProvider<RabbitTemplate> rabbitTemplate;
    private final boolean enabled;
    private final String exchange;
    private final String routingKey;

    public VolunteerEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplate,
                                   @Value("${reverde.events.enabled:true}") boolean enabled,
                                   @Value("${reverde.events.exchange:reverde.events}") String exchange,
                                   @Value("${reverde.events.registered-routing-key:volunteer.registered}") String routingKey) {
        this.rabbitTemplate = rabbitTemplate; this.enabled = enabled; this.exchange = exchange; this.routingKey = routingKey;
    }

    @TransactionalEventListener
    public void onVolunteerRegistered(VolunteerRegistered event) {
        if (!enabled) { log.info("[events disabled] {} -> {}", routingKey, event); return; }
        try {
            rabbitTemplate.getObject().convertAndSend(exchange, routingKey, event);
            log.info("Published {} ({}) for registration {}", routingKey, event.eventId(), event.registrationId());
        } catch (AmqpException ex) {
            // The registration is already committed: report the failure without failing the HTTP request.
            log.error("Could not publish {} ({}): {}", routingKey, event.eventId(), ex.getMessage());
        }
    }
}
