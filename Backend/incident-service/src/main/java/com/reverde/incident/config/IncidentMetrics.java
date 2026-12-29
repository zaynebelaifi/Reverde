package com.reverde.incident.config;

import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.repository.FireIncidentRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

@Component
public class IncidentMetrics implements MeterBinder {
    private final FireIncidentRepository incidents;

    public IncidentMetrics(FireIncidentRepository incidents) { this.incidents = incidents; }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (IncidentStatus status : IncidentStatus.values()) {
            Gauge.builder("reverde.incidents", incidents, repository -> repository.countByStatus(status))
                    .description("Incidents in the database, by status")
                    .tag("status", status.name())
                    .register(registry);
        }
    }
}
