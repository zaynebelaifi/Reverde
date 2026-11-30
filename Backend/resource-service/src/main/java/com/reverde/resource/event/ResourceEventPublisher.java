package com.reverde.resource.event;

import com.reverde.resource.config.ResourceProperties;
import com.reverde.resource.event.ResourceEvents.LowStockDetected;
import com.reverde.resource.event.ResourceEvents.ResourceAllocated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends domain events to RabbitMQ only AFTER the database transaction commits,
 * so consumers never hear about an allocation that was rolled back.
 * When {@code reverde.events.enabled=false} the events are only logged.
 */
@Component
public class ResourceEventPublisher {

    static final String LOW_STOCK_ROUTING_KEY = "resource.low-stock";
    private static final Logger log = LoggerFactory.getLogger(ResourceEventPublisher.class);

    private final ObjectProvider<RabbitTemplate> rabbitTemplate;
    private final ResourceProperties.Events settings;

    public ResourceEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplate, ResourceProperties properties) {
        this.rabbitTemplate = rabbitTemplate;
        this.settings = properties.events();
    }

    @TransactionalEventListener
    public void onResourceAllocated(ResourceAllocated event) {
        send(settings.allocatedRoutingKey(), event, event.eventId());
    }

    @TransactionalEventListener
    public void onLowStock(LowStockDetected event) {
        log.warn("Low stock: equipment {} ({}) has {} unit(s), threshold {}",
                event.equipmentId(), event.equipmentName(), event.availableUnits(), event.minimumStock());
        send(LOW_STOCK_ROUTING_KEY, event, event.eventId());
    }

    private void send(String routingKey, Object event, String eventId) {
        if (!settings.enabled()) {
            log.info("[events disabled] {} -> {}", routingKey, event);
            return;
        }
        try {
            rabbitTemplate.getObject().convertAndSend(settings.exchange(), routingKey, event);
            log.info("Published {} ({}) to {}", routingKey, eventId, settings.exchange());
        } catch (AmqpException ex) {
            // The data is already committed: report the failure without failing the HTTP request.
            log.error("Could not publish {} ({}): {}", routingKey, eventId, ex.getMessage());
        }
    }
}
