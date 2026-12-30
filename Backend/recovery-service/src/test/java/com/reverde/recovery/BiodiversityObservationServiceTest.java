package com.reverde.recovery;

import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.event.BiodiversityObservationApprovedEvent;
import com.reverde.recovery.event.BiodiversityObservationApprovedListener;
import com.reverde.recovery.repository.RecoveryBiodiversityObservationRepository;
import com.reverde.recovery.service.BiodiversityObservationService;
import com.reverde.recovery.service.RecoveryProjectService;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BiodiversityObservationServiceTest {
    private final RecoveryBiodiversityObservationRepository observations = mock(RecoveryBiodiversityObservationRepository.class);
    private final RecoveryProjectService projects = mock(RecoveryProjectService.class);
    private final BiodiversityObservationService service = new BiodiversityObservationService(observations, projects);

    private BiodiversityObservationApprovedEvent event() {
        return new BiodiversityObservationApprovedEvent("event-1", "BiodiversityObservationApproved", Instant.now(),
            12L, 7L, 3L, LocalDateTime.of(2026, 1, 1, 9, 0), "submitter", "reviewer");
    }

    @Test void receivesOnceAndRejectsInvalidMessages() {
        service.receive(event());
        verify(observations).save(argThat(o -> o.getObservationId().equals(12L) && o.getForestZoneId().equals(7L)));
        when(observations.existsByObservationId(12L)).thenReturn(true);
        service.receive(event());
        verify(observations, times(1)).save(any());
        assertThatThrownBy(() -> service.receive(null)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        var invalid = new BiodiversityObservationApprovedEvent("event-2", "Other", Instant.now(),
            13L, 8L, 4L, LocalDateTime.now(), null, null);
        assertThatThrownBy(() -> service.receive(invalid)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test void projectReadsOnlyItsOwnZoneAndValidatesPaging() {
        UUID projectId = UUID.randomUUID();
        RecoveryProject project = mock(RecoveryProject.class);
        when(projects.findProject(projectId)).thenReturn(project);
        when(project.getForestZoneId()).thenReturn("7");
        when(observations.findByForestZoneId(eq(7L), any(Pageable.class))).thenAnswer(call -> Page.empty(call.getArgument(1)));
        var result = service.forProject(projectId, 0, 5);
        assertThat(result.size()).isEqualTo(5);
        verify(observations).findByForestZoneId(eq(7L), argThat(p -> p.getSort().getOrderFor("observedAt") != null));
        assertThatThrownBy(() -> service.forProject(projectId, -1, 5)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.forProject(projectId, 0, 101)).isInstanceOf(ResponseStatusException.class);
        when(project.getForestZoneId()).thenReturn("legacy-zone");
        assertThatThrownBy(() -> service.forProject(projectId, 0, 5)).isInstanceOf(ResponseStatusException.class);
    }

    @Test void listenerForwardsTheEvent() {
        var receiver = mock(BiodiversityObservationService.class);
        var event = event();
        new BiodiversityObservationApprovedListener(receiver).onApproved(event);
        verify(receiver).receive(event);
    }
}
