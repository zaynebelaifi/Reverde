package com.reverde.volunteer.config;

import com.reverde.volunteer.repository.ActivityRepository;
import com.reverde.volunteer.repository.RegistrationRepository;
import com.reverde.volunteer.repository.VolunteerRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

/** Business figures for Prometheus and Grafana, read from the database at each scrape. */
@Component
public class VolunteerMetrics implements MeterBinder {
    private final VolunteerRepository volunteers;
    private final ActivityRepository activities;
    private final RegistrationRepository registrations;

    public VolunteerMetrics(VolunteerRepository volunteers, ActivityRepository activities, RegistrationRepository registrations) {
        this.volunteers = volunteers; this.activities = activities; this.registrations = registrations;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("reverde.volunteers", volunteers, VolunteerRepository::count)
            .description("Volunteer profiles").register(registry);
        Gauge.builder("reverde.activities", activities, ActivityRepository::count)
            .description("Field activities").register(registry);
        Gauge.builder("reverde.registrations", registrations, RegistrationRepository::count)
            .description("Registrations of volunteers to activities").register(registry);
    }
}
