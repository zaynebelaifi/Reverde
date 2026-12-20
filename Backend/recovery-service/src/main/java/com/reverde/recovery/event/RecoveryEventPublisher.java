package com.reverde.recovery.event;

import com.reverde.recovery.domain.OutboxEvent;
import com.reverde.recovery.repository.OutboxDeliveryService;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Publishes durable outbox rows; broker confirmation is required before marking them delivered. */
@Component
public class RecoveryEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(RecoveryEventPublisher.class);
    private final ObjectProvider<RabbitTemplate> rabbitTemplates;
    private final OutboxDeliveryService outbox;
    private final boolean enabled;
    private final String exchange;

    public RecoveryEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplates, OutboxDeliveryService outbox,
                                  @Value("${reverde.events.enabled:true}") boolean enabled,
                                  @Value("${reverde.events.exchange:reverde.events}") String exchange) {
        this.rabbitTemplates = rabbitTemplates;
        this.outbox = outbox;
        this.enabled = enabled;
        this.exchange = exchange;
    }

    @Scheduled(fixedDelayString = "${reverde.events.outbox-poll-ms:1000}")
    public void publishDueEvents() {
        if (!enabled) return;
        RabbitTemplate template = rabbitTemplates.getIfAvailable();
        for (OutboxEvent event : outbox.findDue()) {
            try {
                if (template == null) throw new IllegalStateException("RabbitTemplate is unavailable.");
                CorrelationData correlation = new CorrelationData(event.getEventId());
                MessageProperties properties = new MessageProperties();
                properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                properties.setMessageId(event.getEventId());
                properties.setCorrelationId(event.getEventId());
                template.send(exchange, event.getRoutingKey(),
                    new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), properties), correlation);
                CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirm.isAck()) throw new IllegalStateException("RabbitMQ rejected the message: " + confirm.getReason());
                if (correlation.getReturned() != null) throw new IllegalStateException("RabbitMQ returned an unroutable message.");
                outbox.markPublished(event.getId());
                log.info("Published outbox event {} using {}", event.getEventId(), event.getRoutingKey());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                outbox.scheduleRetry(event.getId(), "Publisher thread interrupted.");
                return;
            } catch (Exception exception) {
                outbox.scheduleRetry(event.getId(), exception.getMessage());
                log.warn("Outbox event {} will be retried: {}", event.getEventId(), exception.getMessage());
            }
        }
    }
}
