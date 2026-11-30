package com.reverde.incident.service;

import com.reverde.incident.dto.DamageAssessmentRequest;
import com.reverde.incident.entity.DamageAssessment;
import com.reverde.incident.repository.DamageAssessmentRepository;
import com.reverde.incident.repository.FireIncidentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class DamageAssessmentService {

    private final DamageAssessmentRepository damageAssessmentRepository;
    private final FireIncidentRepository fireIncidentRepository;

    public DamageAssessmentService(
            DamageAssessmentRepository damageAssessmentRepository,
            FireIncidentRepository fireIncidentRepository) {

        this.damageAssessmentRepository = damageAssessmentRepository;
        this.fireIncidentRepository = fireIncidentRepository;
    }

    // CREATE
    public DamageAssessment createAssessment(
            DamageAssessmentRequest request) {

        validateIncident(request.incidentId());

        DamageAssessment assessment = new DamageAssessment(
                request.incidentId(),
                request.burnedAreaHa(),
                request.severity(),
                request.notes()
        );

        return damageAssessmentRepository.save(assessment);
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<DamageAssessment> getAllAssessments() {

        return damageAssessmentRepository.findAll();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public DamageAssessment getAssessmentById(Long id) {

        return damageAssessmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Damage assessment not found with ID: " + id
                ));
    }

    // READ BY INCIDENT ID
    @Transactional(readOnly = true)
    public List<DamageAssessment> getAssessmentsByIncidentId(
            Long incidentId) {

        validateIncident(incidentId);

        return damageAssessmentRepository.findByIncidentId(incidentId);
    }

    // UPDATE
    public DamageAssessment updateAssessment(
            Long id, DamageAssessmentRequest request) {

        DamageAssessment assessment = getAssessmentById(id);

        validateIncident(request.incidentId());

        assessment.setIncidentId(request.incidentId());
        assessment.setBurnedAreaHa(request.burnedAreaHa());
        assessment.setSeverity(request.severity());
        assessment.setNotes(request.notes());

        return damageAssessmentRepository.save(assessment);
    }

    // DELETE
    public void deleteAssessment(Long id) {

        DamageAssessment assessment = getAssessmentById(id);

        damageAssessmentRepository.delete(assessment);
    }

    // VALIDATE INCIDENT
    private void validateIncident(Long incidentId) {

        if (!fireIncidentRepository.existsById(incidentId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Fire incident not found with ID: " + incidentId
            );
        }
    }
}