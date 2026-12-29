package com.reverde.recovery.event;

import com.reverde.recovery.service.BiodiversityObservationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "reverde.events", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BiodiversityObservationApprovedListener {
    private final BiodiversityObservationService observations;

    public BiodiversityObservationApprovedListener(BiodiversityObservationService observations) {
        this.observations = observations;
    }

    @RabbitListener(queues = "${reverde.events.observation-approved-queue:recovery.biodiversity-observation-approved}")
    public void onApproved(BiodiversityObservationApprovedEvent event) {
        observations.receive(event);
    }
}
