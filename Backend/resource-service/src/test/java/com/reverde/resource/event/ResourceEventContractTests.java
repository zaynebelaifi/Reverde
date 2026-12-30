package com.reverde.resource.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.resource.ResourceTestIdentity;
import com.reverde.resource.event.ResourceEvents.RecoveryProjectCreated;
import com.reverde.resource.event.ResourceEvents.ResourceAllocated;
import com.reverde.resource.repository.ProcessedEventRepository;
import com.reverde.resource.service.RecoveryProjectRefService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Asynchronous contract with recovery-service (no broker needed):
 * the JSON of ResourceAllocated, and the idempotent consumer of RecoveryProjectCreated.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(ResourceTestIdentity.class)
class ResourceEventContractTests {

    static final UUID PROJECT = UUID.fromString("3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11");

    @Autowired MessageConverter converter;
    @Autowired ObjectMapper json;
    @Autowired RecoveryProjectRefService projects;
    @Autowired ProcessedEventRepository processedEvents;
    @Autowired MockMvc mvc;

    @Test
    void resourceAllocatedTravelsAsTheAgreedJson() throws Exception {
        ResourceAllocated event = ResourceAllocated.of(63L, 18L, "Portable pump", PROJECT, 3);

        Message message = converter.toMessage(event, new MessageProperties());
        JsonNode body = json.readTree(new String(message.getBody(), StandardCharsets.UTF_8));

        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(body.get("eventId").asText()).isNotBlank();
        assertThat(body.get("type").asText()).isEqualTo("ResourceAllocated");
        assertThat(body.get("occurredAt").isTextual()).as("ISO-8601 date, not a number").isTrue();
        assertThat(body.get("resourceAllocationId").asLong()).isEqualTo(63);
        assertThat(body.get("equipmentId").asLong()).isEqualTo(18);
        assertThat(body.get("equipmentName").asText()).isEqualTo("Portable pump");
        assertThat(body.get("recoveryProjectId").asText()).isEqualTo(PROJECT.toString());
        assertThat(body.get("quantity").asInt()).isEqualTo(3);
    }

    @Test
    void recoveryProjectCreatedIsReadFromTheAgreedJson() {
        String payload = """
                {"eventId":"e-1","type":"RecoveryProjectCreated","occurredAt":"2026-12-08T09:00:00Z",
                 "recoveryProjectId":"%s","incidentId":"6","name":"Tabarka replanting"}
                """.formatted(PROJECT);
        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setInferredArgumentType(RecoveryProjectCreated.class);

        Object event = converter.fromMessage(new Message(payload.getBytes(StandardCharsets.UTF_8), properties));

        assertThat(event).isEqualTo(new RecoveryProjectCreated("e-1", "RecoveryProjectCreated",
                Instant.parse("2026-12-08T09:00:00Z"), PROJECT, "6", "Tabarka replanting"));
    }

    @Test
    void consumerAppliesAnEventOnlyOnce() throws Exception {
        RecoveryProjectCreated event = new RecoveryProjectCreated("e-42", "RecoveryProjectCreated",
                Instant.parse("2026-12-08T09:00:00Z"), PROJECT, "6", "Tabarka replanting");

        assertThat(projects.record(event)).isTrue();
        assertThat(projects.record(event)).as("redelivered message is skipped").isFalse();
        assertThat(processedEvents.existsById("e-42")).isTrue();

        mvc.perform(get("/api/recovery-projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(PROJECT.toString()))
                .andExpect(jsonPath("$[0].name").value("Tabarka replanting"))
                .andExpect(jsonPath("$[0].incidentId").value("6"));
    }

    @Test
    void invalidMessageGoesToTheDeadLetterQueue() {
        RecoveryProjectRefService service = mock(RecoveryProjectRefService.class);
        RecoveryProjectCreatedListener listener = new RecoveryProjectCreatedListener(service);

        assertThatThrownBy(() -> listener.onRecoveryProjectCreated(
                new RecoveryProjectCreated("e-7", "RecoveryProjectCreated", Instant.now(), null, "6", "No id")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(service);
    }
}
