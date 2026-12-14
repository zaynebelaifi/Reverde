package com.reverde.volunteer.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * RabbitMQ topology of volunteer-service (team diagram, MS5).
 * Producer: VolunteerRegistered on the topic exchange reverde.events.
 * Consumer: volunteer-service owns the queue volunteers.recovery-project-created (key recovery.project.created)
 * and its dead-letter queue volunteers.recovery-project-created.dlq.
 */
@Configuration
public class RabbitConfig {
    /** Events travel as JSON with ISO-8601 dates (Spring Boot's ObjectMapper). */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Configuration
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class Topology {
        @Value("${reverde.events.exchange:reverde.events}") private String exchange;
        @Value("${reverde.events.dead-letter-exchange:reverde.events.dlx}") private String deadLetterExchange;
        @Value("${reverde.events.project-created-queue:volunteers.recovery-project-created}") private String queue;
        @Value("${reverde.events.project-created-routing-key:recovery.project.created}") private String routingKey;

        @Bean TopicExchange reverdeEventsExchange() { return new TopicExchange(exchange, true, false); }
        @Bean DirectExchange reverdeDeadLetterExchange() { return new DirectExchange(deadLetterExchange, true, false); }
        @Bean Queue recoveryProjectCreatedQueue() {
            return QueueBuilder.durable(queue).deadLetterExchange(deadLetterExchange).deadLetterRoutingKey(queue + ".dlq").build();
        }
        @Bean Queue recoveryProjectCreatedDeadLetterQueue() { return QueueBuilder.durable(queue + ".dlq").build(); }
        @Bean Binding recoveryProjectCreatedBinding() {
            return BindingBuilder.bind(recoveryProjectCreatedQueue()).to(reverdeEventsExchange()).with(routingKey);
        }
        @Bean Binding recoveryProjectCreatedDeadLetterBinding() {
            return BindingBuilder.bind(recoveryProjectCreatedDeadLetterQueue()).to(reverdeDeadLetterExchange()).with(queue + ".dlq");
        }
    }
}
