package com.reverde.resource.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Event contracts exchanged through RabbitMQ (exchange {@code reverde.events}).
 * See documentation/contracts/resource-recovery-contract.md (section 2).
 */
public final class ResourceEvents {

    private ResourceEvents() { }

    /** Published by resource-service. Routing key {@code resource.allocated}; consumed by recovery-service. */
    public record ResourceAllocated(
            String eventId,
            String type,
            Instant occurredAt,
            Long resourceAllocationId,
            Long equipmentId,
            String equipmentName,
            UUID recoveryProjectId,
            Integer quantity) {

        public static ResourceAllocated of(Long allocationId, Long equipmentId, String equipmentName,
                                           UUID projectId, Integer quantity) {
            return new ResourceAllocated(UUID.randomUUID().toString(), "ResourceAllocated", Instant.now(),
                    allocationId, equipmentId, equipmentName, projectId, quantity);
        }
    }

    /** Published by resource-service. Routing key {@code resource.low-stock}; lets coordinators plan restocking. */
    public record LowStockDetected(
            String eventId,
            String type,
            Instant occurredAt,
            Long equipmentId,
            String equipmentName,
            Integer availableUnits,
            Integer minimumStock) {

        public static LowStockDetected of(Long equipmentId, String name, Integer available, Integer minimum) {
            return new LowStockDetected(UUID.randomUUID().toString(), "LowStockDetected", Instant.now(),
                    equipmentId, name, available, minimum);
        }
    }

    /**
     * Published by recovery-service. Routing key {@code recovery.project.created};
     * consumed here from the queue {@code resources.recovery-project-created}.
     */
    public record RecoveryProjectCreated(
            String eventId,
            String type,
            Instant occurredAt,
            UUID recoveryProjectId,
            String incidentId,
            String name) { }
}
