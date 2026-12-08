package com.reverde.resource.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology of resource-service (contract: documentation/contracts/resource-recovery-contract.md).
 * <ul>
 *   <li>Producer side: the shared topic exchange {@code reverde.events} (ResourceAllocated, LowStockDetected).</li>
 *   <li>Consumer side: this service owns the queue {@code resources.recovery-project-created}, bound to
 *       {@code recovery.project.created}. A message that cannot be processed goes to its dead-letter queue.</li>
 * </ul>
 */
@Configuration
public class RabbitConfig {

    /** Events travel as JSON, with ISO-8601 dates (Spring Boot's ObjectMapper). */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    TopicExchange reverdeEventsExchange(ResourceProperties properties) {
        return new TopicExchange(properties.events().exchange(), true, false);
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    DirectExchange reverdeDeadLetterExchange(ResourceProperties properties) {
        return new DirectExchange(properties.events().deadLetterExchange(), true, false);
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    Queue recoveryProjectCreatedQueue(ResourceProperties properties) {
        ResourceProperties.Events events = properties.events();
        return QueueBuilder.durable(events.projectCreatedQueue())
                .deadLetterExchange(events.deadLetterExchange())
                .deadLetterRoutingKey(events.projectCreatedQueue() + ".dlq")
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    Queue recoveryProjectCreatedDeadLetterQueue(ResourceProperties properties) {
        return QueueBuilder.durable(properties.events().projectCreatedQueue() + ".dlq").build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    Binding recoveryProjectCreatedBinding(ResourceProperties properties) {
        ResourceProperties.Events events = properties.events();
        return BindingBuilder.bind(recoveryProjectCreatedQueue(properties))
                .to(reverdeEventsExchange(properties))
                .with(events.projectCreatedRoutingKey());
    }

    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    Binding recoveryProjectCreatedDeadLetterBinding(ResourceProperties properties) {
        String queue = properties.events().projectCreatedQueue();
        return BindingBuilder.bind(recoveryProjectCreatedDeadLetterQueue(properties))
                .to(reverdeDeadLetterExchange(properties))
                .with(queue + ".dlq");
    }
}
