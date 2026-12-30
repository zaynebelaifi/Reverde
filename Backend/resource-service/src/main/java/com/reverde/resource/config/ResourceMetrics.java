package com.reverde.resource.config;

import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.repository.EquipmentRepository;
import com.reverde.resource.repository.ResourceAllocationRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

/** Business figures for Prometheus and Grafana, read from the database at each scrape. */
@Component
public class ResourceMetrics implements MeterBinder {

    private final EquipmentRepository equipment;
    private final ResourceAllocationRepository allocations;

    public ResourceMetrics(EquipmentRepository equipment, ResourceAllocationRepository allocations) {
        this.equipment = equipment;
        this.allocations = allocations;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("reverde.equipment.units", equipment, EquipmentRepository::sumAvailableUnits)
                .description("Equipment units, by state").tag("state", "available").register(registry);
        Gauge.builder("reverde.equipment.units", allocations, a -> a.sumQuantityByStatus(AllocationStatus.ACTIVE))
                .description("Equipment units, by state").tag("state", "allocated").register(registry);
        Gauge.builder("reverde.equipment.low.stock", equipment, EquipmentRepository::countLowStock)
                .description("Equipment items at or below their minimum stock").register(registry);
    }
}
