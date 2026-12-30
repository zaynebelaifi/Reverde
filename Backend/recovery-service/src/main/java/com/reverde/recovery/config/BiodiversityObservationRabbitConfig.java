package com.reverde.recovery.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BiodiversityObservationRabbitConfig {
    @Bean
    Queue recoveryObservationQueue(
        @Value("${reverde.events.observation-approved-queue:recovery.biodiversity-observation-approved}") String name,
        DirectExchange reverdeEventsDeadLetterExchange) {
        return QueueBuilder.durable(name).deadLetterExchange(reverdeEventsDeadLetterExchange.getName())
            .deadLetterRoutingKey(name + ".dlq").build();
    }

    @Bean
    Queue recoveryObservationDeadLetterQueue(
        @Value("${reverde.events.observation-approved-queue:recovery.biodiversity-observation-approved}") String name) {
        return QueueBuilder.durable(name + ".dlq").build();
    }

    @Bean
    Binding recoveryObservationBinding(@Qualifier("recoveryObservationQueue") Queue queue,
        TopicExchange reverdeEventsExchange,
        @Value("${reverde.events.observation-approved-routing-key:forest.observation.approved}") String key) {
        return BindingBuilder.bind(queue).to(reverdeEventsExchange).with(key);
    }

    @Bean
    Binding recoveryObservationDeadLetterBinding(
        @Qualifier("recoveryObservationDeadLetterQueue") Queue queue, DirectExchange reverdeEventsDeadLetterExchange) {
        return BindingBuilder.bind(queue).to(reverdeEventsDeadLetterExchange).with(queue.getName());
    }
}
