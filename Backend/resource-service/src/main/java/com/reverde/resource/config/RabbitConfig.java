package com.reverde.resource.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    /** Events are sent as JSON (see the contract in diagram 16). */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /** Declares the shared topic exchange only when event publishing is enabled. */
    @Bean
    @ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true")
    TopicExchange reverdeEventsExchange(ResourceProperties properties) {
        return new TopicExchange(properties.events().exchange(), true, false);
    }
}
