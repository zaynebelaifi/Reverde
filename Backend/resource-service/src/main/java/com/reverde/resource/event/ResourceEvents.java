package com.reverde.resource.event;

import java.time.Instant;
import java.util.UUID;

/** Domain events published by resource-service (contracts from diagram 16). */
public final class ResourceEvents {

    private ResourceEvents() { }

    /** Routing key {@code resource.allocated}; consumed by recovery-service. */
    public record ResourceAllocated(
            String eventId,
            String type,
            Instant occurredAt,
            Long resourceAllocationId,
            Long equipmentId,
            Long recoveryProjectId,
            Integer quantity) {

        public static ResourceAllocated of(Long allocationId, Long equipmentId, Long projectId, Integer quantity) {
            return new ResourceAllocated(UUID.randomUUID().toString(), "ResourceAllocated", Instant.now(),
                    allocationId, equipmentId, projectId, quantity);
        }
    }

    /** Routing key {@code resource.low-stock}; lets coordinators plan restocking. */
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
}
