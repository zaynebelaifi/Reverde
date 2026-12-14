package com.reverde.resource.event;

import com.reverde.resource.event.ResourceEvents.RecoveryProjectCreated;
import com.reverde.resource.service.RecoveryProjectRefService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumer of RecoveryProjectCreated (published by recovery-service, routing key recovery.project.created).
 * The message is acknowledged only after the database transaction succeeds; an invalid message is rejected
 * without requeue and lands in resources.recovery-project-created.dlq.
 */
@Component
@ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RecoveryProjectCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectCreatedListener.class);

    private final RecoveryProjectRefService projects;

    public RecoveryProjectCreatedListener(RecoveryProjectRefService projects) {
        this.projects = projects;
    }

    @RabbitListener(queues = "${reverde.events.project-created-queue:resources.recovery-project-created}")
    public void onRecoveryProjectCreated(RecoveryProjectCreated event) {
        if (event == null || event.eventId() == null || event.recoveryProjectId() == null
                || event.name() == null || event.name().isBlank()) {
            log.warn("Invalid RecoveryProjectCreated rejected to the dead-letter queue: {}", event);
            throw new AmqpRejectAndDontRequeueException("RecoveryProjectCreated is missing eventId, project id or name");
        }
        projects.record(event);
    }
}
