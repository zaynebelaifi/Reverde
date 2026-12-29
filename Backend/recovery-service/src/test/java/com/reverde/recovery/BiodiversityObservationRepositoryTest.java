package com.reverde.recovery;

import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.event.BiodiversityObservationApprovedEvent;
import com.reverde.recovery.repository.RecoveryBiodiversityObservationRepository;
import com.reverde.recovery.service.BiodiversityObservationService;
import com.reverde.recovery.service.RecoveryProjectService;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DataJpaTest
class BiodiversityObservationRepositoryTest {
    @Autowired RecoveryBiodiversityObservationRepository observations;

    @Test void sharesOnlyMatchingZoneObservationsAcrossProjects() {
        var projects = mock(RecoveryProjectService.class);
        UUID first = UUID.randomUUID(), second = UUID.randomUUID(), other = UUID.randomUUID();
        RecoveryProject zoneSeven = mock(RecoveryProject.class), zoneEight = mock(RecoveryProject.class);
        when(zoneSeven.getForestZoneId()).thenReturn("7");
        when(zoneEight.getForestZoneId()).thenReturn("8");
        when(projects.findProject(first)).thenReturn(zoneSeven);
        when(projects.findProject(second)).thenReturn(zoneSeven);
        when(projects.findProject(other)).thenReturn(zoneEight);
        var service = new BiodiversityObservationService(observations, projects);
        service.receive(event("a", 12L, 7L));
        service.receive(event("b", 13L, 8L));
        service.receive(event("c", 14L, 7L));
        service.receive(event("a", 12L, 7L));
        observations.flush();
        assertThat(service.forProject(first, 0, 1).totalElements()).isEqualTo(2);
        assertThat(service.forProject(second, 0, 10).content()).extracting(o -> o.getObservationId())
            .containsExactlyInAnyOrder(12L, 14L);
        assertThat(service.forProject(other, 0, 10).content()).extracting(o -> o.getObservationId())
            .containsExactly(13L);
    }

    private BiodiversityObservationApprovedEvent event(String id, Long observation, Long zone) {
        return new BiodiversityObservationApprovedEvent(id, "BiodiversityObservationApproved", Instant.now(),
            observation, zone, 3L, LocalDateTime.of(2026, 1, 1, 9, 0), null, null);
    }
}
