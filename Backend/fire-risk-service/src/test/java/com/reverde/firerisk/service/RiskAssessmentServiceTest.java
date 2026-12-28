package com.reverde.firerisk.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.reverde.firerisk.client.ForestZoneDto;
import com.reverde.firerisk.dto.RiskAssessmentRequest;
import com.reverde.firerisk.dto.RiskAssessmentResponse;
import com.reverde.firerisk.entity.RiskAssessment;
import com.reverde.firerisk.entity.RiskAssessmentSource;
import com.reverde.firerisk.entity.RiskLevel;
import com.reverde.firerisk.repository.RiskAssessmentRepository;
import com.reverde.firerisk.repository.RiskThresholdRepository;
import com.reverde.firerisk.repository.WeatherRecordRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class RiskAssessmentServiceTest {
    @Mock RiskAssessmentRepository repository;
    @Mock WeatherRecordRepository weatherRecords;
    @Mock ForestZoneLookupService forestZones;
    @Mock RiskThresholdRepository thresholds;
    @InjectMocks RiskAssessmentService service;

    private static final Instant PAST = Instant.parse("2026-12-13T12:00:00Z");

    @Test
    void theLevelIsCalculatedFromTheScore() {
        when(forestZones.requireZone(4L)).thenReturn(new ForestZoneDto(4L, "North Ridge", "Jendouba", 36.8, 8.7));
        when(thresholds.findAll()).thenReturn(List.of());
        when(repository.save(any(RiskAssessment.class))).thenAnswer(call -> call.getArgument(0));

        RiskAssessmentResponse response = service.create(new RiskAssessmentRequest(4L, 95, null, PAST, null));

        assertEquals(RiskLevel.VERY_HIGH, response.riskLevel());
        assertEquals(95, response.riskScore());
        assertEquals(RiskAssessmentSource.MANUAL, response.source());
    }

    @Test
    void aLevelThatContradictsTheScoreIsRefused() {
        when(forestZones.requireZone(4L)).thenReturn(new ForestZoneDto(4L, "North Ridge", "Jendouba", 36.8, 8.7));
        when(thresholds.findAll()).thenReturn(List.of());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(new RiskAssessmentRequest(4L, 95, RiskLevel.LOW, PAST, null)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("VERY_HIGH"));
        verify(repository, never()).save(any(RiskAssessment.class));
    }
}
