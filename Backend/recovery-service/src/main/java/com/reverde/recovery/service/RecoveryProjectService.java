package com.reverde.recovery.service;

import com.reverde.recovery.domain.PlantingRecord;
import com.reverde.recovery.domain.ProjectStatus;
import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.dto.CreatePlantingRecordRequest;
import com.reverde.recovery.dto.CreateRecoveryProjectRequest;
import com.reverde.recovery.repository.PlantingRecordRepository;
import com.reverde.recovery.repository.RecoveryProjectRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class RecoveryProjectService {
    private final RecoveryProjectRepository projects;
    private final PlantingRecordRepository plantings;

    public RecoveryProjectService(RecoveryProjectRepository projects, PlantingRecordRepository plantings) {
        this.projects = projects;
        this.plantings = plantings;
    }

    @Transactional
    public RecoveryProject createProject(CreateRecoveryProjectRequest request) {
        requireText(request.incidentId(), "incidentId");
        requireText(request.forestZoneId(), "forestZoneId");
        requireText(request.name(), "name");
        requireDate(request.plannedStartDate(), "plannedStartDate");
        requireDate(request.targetCompletionDate(), "targetCompletionDate");
        if (request.targetCompletionDate().isBefore(request.plannedStartDate())) {
            throw badRequest("targetCompletionDate must be on or after plannedStartDate.");
        }

        Instant now = Instant.now();
        RecoveryProject project = new RecoveryProject(
            request.incidentId().trim(), request.forestZoneId().trim(), request.name().trim(),
            cleanOptional(request.description()), ProjectStatus.PLANNED,
            request.plannedStartDate(), request.targetCompletionDate(), now, now
        );
        return projects.save(project);
    }

    public List<RecoveryProject> findAllProjects() {
        return projects.findAllByOrderByCreatedAtAsc();
    }

    public RecoveryProject findProject(UUID projectId) {
        return projects.findById(projectId)
            .orElseThrow(() -> notFound("Recovery project", projectId));
    }

    @Transactional
    public RecoveryProject updateStatus(UUID projectId, ProjectStatus status) {
        if (status == null) {
            throw badRequest("status is required.");
        }
        RecoveryProject project = findProject(projectId);
        project.changeStatus(status);
        return projects.save(project);
    }

    @Transactional
    public PlantingRecord addPlanting(UUID projectId, CreatePlantingRecordRequest request) {
        RecoveryProject project = findProject(projectId);
        requireText(request.speciesId(), "speciesId");
        requireDate(request.plantedOn(), "plantedOn");
        if (request.quantity() <= 0) {
            throw badRequest("quantity must be greater than zero.");
        }
        if ((request.latitude() == null) != (request.longitude() == null)) {
            throw badRequest("latitude and longitude must be supplied together.");
        }
        if (request.latitude() != null
            && (request.latitude() < -90 || request.latitude() > 90
                || request.longitude() < -180 || request.longitude() > 180)) {
            throw badRequest("Coordinates are outside their valid ranges.");
        }

        PlantingRecord planting = new PlantingRecord(
            project, request.speciesId().trim(), request.quantity(), request.plantedOn(),
            request.latitude(), request.longitude(), cleanOptional(request.notes()), Instant.now()
        );
        return plantings.save(planting);
    }

    public List<PlantingRecord> findPlantings(UUID projectId) {
        findProject(projectId);
        return plantings.findByProject_IdOrderByPlantedOnAsc(projectId);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw badRequest(field + " is required.");
        }
    }

    private static void requireDate(LocalDate value, String field) {
        if (value == null) {
            throw badRequest(field + " is required.");
        }
    }

    private static String cleanOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String type, UUID id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " was not found.");
    }
}
