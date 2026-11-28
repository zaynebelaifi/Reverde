package com.reverde.resource.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Feature switches for integrations that depend on other teams' services.
 * Both are off by default so the service runs on its own.
 *
 * @param recovery check recovery projects through recovery-service (Eureka + REST)
 * @param events   publish domain events to RabbitMQ
 */
@ConfigurationProperties(prefix = "reverde")
public record ResourceProperties(Recovery recovery, Events events) {

    public ResourceProperties {
        recovery = recovery == null ? new Recovery(false, "http://recovery-service") : recovery;
        events = events == null ? new Events(false, "reverde.events", "resource.allocated") : events;
    }

    /** @param baseUrl logical URL resolved by the Eureka load balancer, e.g. http://recovery-service */
    public record Recovery(boolean validationEnabled, String baseUrl) { }

    public record Events(boolean enabled, String exchange, String allocatedRoutingKey) { }
}
