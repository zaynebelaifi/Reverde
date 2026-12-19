package com.reverde.recovery;

import com.reverde.recovery.domain.ProjectStatus;
import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.dto.RepairIncidentReferenceRequest;
import com.reverde.recovery.repository.PlantingInspectionRepository;
import com.reverde.recovery.repository.PlantingRecordRepository;
import com.reverde.recovery.repository.RecoveryProjectHistoryRepository;
import com.reverde.recovery.repository.RecoveryProjectRepository;
import com.reverde.recovery.repository.RecoveryProjectWriter;
import com.reverde.recovery.client.IncidentServiceClient;
import com.reverde.recovery.service.IncidentLookup;
import com.reverde.recovery.service.RecoveryProjectService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class IncidentReferenceRepairTest {
    private final RecoveryProjectRepository projects = mock(RecoveryProjectRepository.class);
    private final RecoveryProjectHistoryRepository history = mock(RecoveryProjectHistoryRepository.class);
    private final IncidentLookup incidents = mock(IncidentLookup.class);
    private final RecoveryProjectService service = new RecoveryProjectService(projects,
        mock(PlantingRecordRepository.class), mock(PlantingInspectionRepository.class), history,
        mock(IncidentServiceClient.class), incidents, mock(RecoveryProjectWriter.class));
    private final UUID id = UUID.randomUUID();

    private RecoveryProject project(String incident, String zone) {
        return new RecoveryProject(incident, zone, "Legacy project", null, ProjectStatus.PLANNED,
            LocalDate.now(), LocalDate.now().plusDays(30), Instant.now(), Instant.now());
    }

    @Test void repairsMalformedReferencesAfterVerificationAndRecordsHistory() {
        RecoveryProject project = project("docker-test-001", "zone-test-001");
        when(projects.findForReferenceRepair(id)).thenReturn(Optional.of(project));
        service.repairIncidentReference(id, new RepairIncidentReferenceRequest("31", "7"), "officer");
        verify(incidents).requireVerified(31L, 7L);
        verify(history).save(any());
        assertThat(project.getIncidentId()).isEqualTo("31");
        assertThat(project.getForestZoneId()).isEqualTo("7");
    }

    @Test void refusesToChangeAlreadyNumericReferences() {
        when(projects.findForReferenceRepair(id)).thenReturn(Optional.of(project("31", "7")));
        assertThatThrownBy(() -> service.repairIncidentReference(id,
            new RepairIncidentReferenceRequest("32", "8"), null))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verifyNoInteractions(incidents, history);
    }

    @Test void failedVerificationLeavesLegacyDataUnchanged() {
        RecoveryProject project = project("string", "string");
        when(projects.findForReferenceRepair(id)).thenReturn(Optional.of(project));
        when(incidents.requireVerified(31L, 7L)).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT));
        assertThatThrownBy(() -> service.repairIncidentReference(id,
            new RepairIncidentReferenceRequest("31", "7"), null)).isInstanceOf(ResponseStatusException.class);
        assertThat(project.getIncidentId()).isEqualTo("string");
        verifyNoInteractions(history);
    }
}
