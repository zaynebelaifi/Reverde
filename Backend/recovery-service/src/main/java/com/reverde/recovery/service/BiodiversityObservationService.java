package com.reverde.recovery.service;

import com.reverde.recovery.domain.RecoveryBiodiversityObservation;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.event.BiodiversityObservationApprovedEvent;
import com.reverde.recovery.repository.RecoveryBiodiversityObservationRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BiodiversityObservationService {
    private final RecoveryBiodiversityObservationRepository observations;
    private final RecoveryProjectService projects;

    public BiodiversityObservationService(RecoveryBiodiversityObservationRepository observations,
                                          RecoveryProjectService projects) {
        this.observations = observations;
        this.projects = projects;
    }

    @Transactional
    public void receive(BiodiversityObservationApprovedEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank() || event.eventId().length() > 36
            || !"BiodiversityObservationApproved".equals(event.type()) || event.occurredAt() == null
            || event.observedAt() == null || !positive(event.observationId()) || !positive(event.forestZoneId())
            || !positive(event.speciesId())) {
            throw new AmqpRejectAndDontRequeueException("Invalid approved biodiversity observation.");
        }
        if (observations.existsByEventId(event.eventId()) || observations.existsByObservationId(event.observationId())) return;
        observations.save(new RecoveryBiodiversityObservation(event, Instant.now()));
    }

    @Transactional(readOnly = true)
    public PageResult<RecoveryBiodiversityObservation> forProject(UUID projectId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must be nonnegative and size between 1 and 100.");
        }
        String zone = projects.findProject(projectId).getForestZoneId();
        long zoneId;
        try {
            zoneId = Long.parseLong(zone == null ? "" : zone.trim());
            if (zoneId <= 0) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Project has no valid forest zone reference.");
        }
        var request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "observedAt").and(Sort.by("id")));
        return PageResult.from(observations.findByForestZoneId(zoneId, request));
    }

    private static boolean positive(Long value) { return value != null && value > 0; }
}
