package com.reverde.incident.service;

import com.reverde.incident.dto.FireIncidentRequest;
import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.repository.FireIncidentRepository;
import com.reverde.incident.repository.DamageAssessmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

@Service
@Transactional
public class FireIncidentService {

    private final FireIncidentRepository fireIncidentRepository;
    private final DamageAssessmentRepository damageAssessmentRepository;

    public FireIncidentService(
            FireIncidentRepository fireIncidentRepository,
            DamageAssessmentRepository damageAssessmentRepository) {

        this.fireIncidentRepository = fireIncidentRepository;
        this.damageAssessmentRepository = damageAssessmentRepository;
    }

    // CREATE
    public FireIncident createIncident(FireIncidentRequest request) {

        FireIncident incident = new FireIncident(
                request.forestZoneId(),
                request.fireDate(),
                request.latitude(),
                request.longitude()
        );

        incident.setStatus(IncidentStatus.REPORTED);

        return fireIncidentRepository.save(incident);
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<FireIncident> getAllIncidents() {

        return fireIncidentRepository.findAll();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public FireIncident getIncidentById(Long id) {

        return fireIncidentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Fire incident not found with ID: " + id
                ));
    }

    // UPDATE
    public FireIncident updateIncident(
            Long id, FireIncidentRequest request) {

        FireIncident incident = getIncidentById(id);

        incident.setForestZoneId(request.forestZoneId());
        incident.setFireDate(request.fireDate());
        incident.setLatitude(request.latitude());
        incident.setLongitude(request.longitude());

        return fireIncidentRepository.save(incident);
    }

    // DELETE
    public void deleteIncident(Long id) {

        FireIncident incident = getIncidentById(id);

        if (damageAssessmentRepository.existsByIncidentId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete an incident with damage assessments"
            );
        }

        try {
            fireIncidentRepository.delete(incident);
            fireIncidentRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete this incident because it is referenced",
                    exception
            );
        }
    }

    public FireIncident updateStatus(Long id, IncidentStatus newStatus) {

        FireIncident incident = getIncidentById(id);

        IncidentStatus currentStatus = incident.getStatus();

        // Allow repeated requests with the same status
        if (currentStatus == newStatus) {
            return incident;
        }

        boolean validTransition =
                (currentStatus == IncidentStatus.REPORTED
                        && newStatus == IncidentStatus.VERIFIED)
                        ||
                        (currentStatus == IncidentStatus.VERIFIED
                                && newStatus == IncidentStatus.CLOSED);

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid status transition from "
                            + currentStatus + " to " + newStatus
            );
        }

        incident.setStatus(newStatus);

        return fireIncidentRepository.save(incident);
    }
}