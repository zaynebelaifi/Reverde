package com.reverde.firerisk.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.reverde.firerisk.entity.WeatherRecord;
import com.reverde.firerisk.repository.RiskAssessmentRepository;
import com.reverde.firerisk.repository.WeatherRecordRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class WeatherRecordServiceTest {
    @Mock WeatherRecordRepository repository;
    @Mock ForestZoneLookupService forestZones;
    @Mock RiskAssessmentRepository assessments;
    @InjectMocks WeatherRecordService service;

    @Test
    void aWeatherRecordUsedByAssessmentsCannotBeDeletedAndAnswers409() {
        WeatherRecord record = new WeatherRecord();
        when(repository.findById(1L)).thenReturn(Optional.of(record));
        when(assessments.countByWeatherRecordId(1L)).thenReturn(2L);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.delete(1L));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertTrue(exception.getReason().contains("2 risk assessments"));
        verify(repository, never()).delete(any(WeatherRecord.class));
    }

    @Test
    void anUnusedWeatherRecordIsDeleted() {
        WeatherRecord record = new WeatherRecord();
        when(repository.findById(1L)).thenReturn(Optional.of(record));
        when(assessments.countByWeatherRecordId(1L)).thenReturn(0L);

        service.delete(1L);

        verify(repository).delete(record);
    }
}
