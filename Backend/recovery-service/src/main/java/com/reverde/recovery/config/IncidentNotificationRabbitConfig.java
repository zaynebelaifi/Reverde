package com.reverde.recovery.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Durable queue and dead-letter route owned by Recovery. */
@Configuration
@ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
public class IncidentNotificationRabbitConfig {
    @Bean
    DirectExchange reverdeEventsDeadLetterExchange(
        @Value("${reverde.events.dead-letter-exchange:reverde.events.dlx}") String name) {
        return new DirectExchange(name, true, false);
    }

    @Bean
    Queue recoveryIncidentVerifiedQueue(
        @Value("${reverde.events.incident-verified-queue:recovery.incident-verified}") String queue,
        DirectExchange reverdeEventsDeadLetterExchange) {
        return QueueBuilder.durable(queue)
            .deadLetterExchange(reverdeEventsDeadLetterExchange.getName())
            .deadLetterRoutingKey(queue + ".dlq")
            .build();
    }

    @Bean
    Queue recoveryIncidentVerifiedDeadLetterQueue(
        @Value("${reverde.events.incident-verified-queue:recovery.incident-verified}") String queue) {
        return QueueBuilder.durable(queue + ".dlq").build();
    }

    @Bean
    Binding recoveryIncidentVerifiedBinding(Queue recoveryIncidentVerifiedQueue,
        TopicExchange reverdeEventsExchange,
        @Value("${reverde.events.incident-verified-routing-key:incident.verified}") String routingKey) {
        return BindingBuilder.bind(recoveryIncidentVerifiedQueue).to(reverdeEventsExchange).with(routingKey);
    }

    @Bean
    Binding recoveryIncidentVerifiedDeadLetterBinding(Queue recoveryIncidentVerifiedDeadLetterQueue,
        DirectExchange reverdeEventsDeadLetterExchange,
        @Value("${reverde.events.incident-verified-queue:recovery.incident-verified}") String queue) {
        return BindingBuilder.bind(recoveryIncidentVerifiedDeadLetterQueue)
            .to(reverdeEventsDeadLetterExchange).with(queue + ".dlq");
    }
}
