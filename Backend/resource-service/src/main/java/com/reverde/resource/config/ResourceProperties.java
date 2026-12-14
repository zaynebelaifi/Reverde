package com.reverde.resource.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the two integrations with recovery-service.
 *
 * @param recovery synchronous check of recovery projects through recovery-service (Eureka + REST)
 * @param events   asynchronous events through RabbitMQ (publish ResourceAllocated, consume RecoveryProjectCreated)
 */
@ConfigurationProperties(prefix = "reverde")
public record ResourceProperties(Recovery recovery, Events events) {

    public ResourceProperties {
        recovery = recovery == null ? new Recovery(true, "http://recovery-service") : recovery;
        events = events == null ? new Events(true, null, null, null, null, null) : events;
    }

    /** @param baseUrl logical URL resolved by the Eureka load balancer, e.g. http://recovery-service */
    public record Recovery(boolean validationEnabled, String baseUrl) { }

    /**
     * @param exchange                 shared topic exchange, declared by every producer
     * @param allocatedRoutingKey      key of ResourceAllocated (this service publishes it)
     * @param projectCreatedRoutingKey key of RecoveryProjectCreated (this service consumes it)
     * @param projectCreatedQueue      queue owned by this service for RecoveryProjectCreated
     * @param deadLetterExchange       rejected messages go there, then to {@code <queue>.dlq}
     */
    public record Events(boolean enabled, String exchange, String allocatedRoutingKey,
                         String projectCreatedRoutingKey, String projectCreatedQueue, String deadLetterExchange) {
        public Events {
            exchange = exchange == null ? "reverde.events" : exchange;
            allocatedRoutingKey = allocatedRoutingKey == null ? "resource.allocated" : allocatedRoutingKey;
            projectCreatedRoutingKey = projectCreatedRoutingKey == null ? "recovery.project.created" : projectCreatedRoutingKey;
            projectCreatedQueue = projectCreatedQueue == null ? "resources.recovery-project-created" : projectCreatedQueue;
            deadLetterExchange = deadLetterExchange == null ? "reverde.events.dlx" : deadLetterExchange;
        }
    }
}
