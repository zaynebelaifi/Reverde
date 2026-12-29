package com.reverde.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.recovery.config.BiodiversityObservationRabbitConfig;
import com.reverde.recovery.config.IncidentNotificationRabbitConfig;
import com.reverde.recovery.config.RabbitConfig;
import com.reverde.recovery.event.BiodiversityObservationApprovedEvent;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;

class BiodiversityObservationMessagingTest {
    @Test void bindsAnIndependentDurableQueue() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ObjectMapper.class, () -> new ObjectMapper().findAndRegisterModules());
            context.register(RabbitConfig.class, IncidentNotificationRabbitConfig.class, BiodiversityObservationRabbitConfig.class);
            context.refresh();
            Queue queue = context.getBean("recoveryObservationQueue", Queue.class);
            Binding binding = context.getBean("recoveryObservationBinding", Binding.class);
            assertThat(queue.getName()).isEqualTo("recovery.biodiversity-observation-approved");
            assertThat(queue.isDurable()).isTrue();
            assertThat(binding.getExchange()).isEqualTo("reverde.events");
            assertThat(binding.getRoutingKey()).isEqualTo("forest.observation.approved");
        }
    }

    @Test void readsProducerJsonIntoTheConsumerEvent() {
        String json = """
            {"eventId":"event-1","type":"BiodiversityObservationApproved","occurredAt":"2026-01-01T10:00:00Z",
             "observationId":12,"forestZoneId":7,"speciesId":3,"observedAt":"2026-01-01T09:00:00",
             "submittedBy":"submitter","reviewedById":"reviewer"}
            """;
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setHeader("__TypeId__", "com.reverde.forestbiodiversity.event.BiodiversityObservationApproved");
        properties.setInferredArgumentType(BiodiversityObservationApprovedEvent.class);
        var converter = new Jackson2JsonMessageConverter(new ObjectMapper().findAndRegisterModules());
        Object result = converter.fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), properties));
        assertThat(result).isInstanceOf(BiodiversityObservationApprovedEvent.class);
        assertThat(((BiodiversityObservationApprovedEvent) result).forestZoneId()).isEqualTo(7L);
    }
}
