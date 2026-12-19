package com.reverde.recovery.service;

import com.reverde.recovery.client.DamageAssessmentResponse;
import com.reverde.recovery.client.IncidentContext;
import com.reverde.recovery.client.IncidentServiceClient;
import com.reverde.recovery.domain.PlantingInspection;
import com.reverde.recovery.domain.PlantingRecord;
import com.reverde.recovery.domain.ProjectStatus;
import com.reverde.recovery.domain.RecoveryProject;
import com.reverde.recovery.domain.RecoveryProjectHistory;
import com.reverde.recovery.dto.CreatePlantingInspectionRequest;
import com.reverde.recovery.dto.CreatePlantingRecordRequest;
import com.reverde.recovery.dto.CreateRecoveryProjectRequest;
import com.reverde.recovery.dto.PageResult;
import com.reverde.recovery.dto.RepairIncidentReferenceRequest;
import com.reverde.recovery.dto.PlantingSurvivalSummary;
import com.reverde.recovery.dto.UpdatePlantingRecordRequest;
import com.reverde.recovery.dto.UpdateRecoveryProjectRequest;
import com.reverde.recovery.repository.PlantingInspectionRepository;
import com.reverde.recovery.repository.PlantingRecordRepository;
import com.reverde.recovery.repository.RecoveryProjectHistoryRepository;
import com.reverde.recovery.repository.RecoveryProjectRepository;
import com.reverde.recovery.repository.RecoveryProjectWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class RecoveryProjectService {
    private static final Set<String> PROJECT_SORT_FIELDS = Set.of(
        "createdAt", "updatedAt", "name", "status", "plannedStartDate", "targetCompletionDate");
    private static final Set<String> PLANTING_SORT_FIELDS = Set.of(
        "plantedOn", "quantity", "speciesId", "createdAt");

    private final RecoveryProjectRepository projects;
    private final PlantingRecordRepository plantings;
    private final PlantingInspectionRepository inspections;
    private final RecoveryProjectHistoryRepository history;
    private final IncidentServiceClient incidents;
    private final IncidentLookup incidentLookup;
    private final RecoveryProjectWriter projectWriter;

    public RecoveryProjectService(RecoveryProjectRepository projects, PlantingRecordRepository plantings,
                                  PlantingInspectionRepository inspections, RecoveryProjectHistoryRepository history,
                                  IncidentServiceClient incidents, IncidentLookup incidentLookup,
                                  RecoveryProjectWriter projectWriter) {
        this.projects = projects;
        this.plantings = plantings;
        this.inspections = inspections;
        this.history = history;
        this.incidents = incidents;
        this.incidentLookup = incidentLookup;
        this.projectWriter = projectWriter;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RecoveryProject createProject(CreateRecoveryProjectRequest request, String actorId) {
        requireProjectFields(request.name(), request.plannedStartDate(), request.targetCompletionDate());
        Long incidentId = positiveId(request.incidentId(), "incidentId");
        Long zoneId = positiveId(request.forestZoneId(), "forestZoneId");
        incidentLookup.requireVerified(incidentId, zoneId);
        Instant now = Instant.now();
        RecoveryProject project = new RecoveryProject(incidentId.toString(), zoneId.toString(),
            request.name().trim(), cleanOptional(request.description()), ProjectStatus.PLANNED,
            request.plannedStartDate(), request.targetCompletionDate(), now, now);
        return projectWriter.saveAndPublishCreated(project, cleanActor(actorId));
    }

    public List<RecoveryProject> findAllProjects() {
        return projects.findAllByOrderByCreatedAtAsc();
    }

    public PageResult<RecoveryProject> searchProjects(ProjectStatus status, String incidentId, String forestZoneId,
                                                       String name, LocalDate plannedStartFrom,
                                                       LocalDate plannedStartTo, int page, int size,
                                                       String sortBy, String direction) {
        validateDateRange(plannedStartFrom, plannedStartTo, "plannedStartFrom", "plannedStartTo");
        Sort sort = sort(sortBy, direction, PROJECT_SORT_FIELDS, "createdAt");
        Specification<RecoveryProject> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        if (hasText(incidentId)) spec = spec.and((root, query, cb) -> cb.equal(root.get("incidentId"), incidentId.trim()));
        if (hasText(forestZoneId)) spec = spec.and((root, query, cb) -> cb.equal(root.get("forestZoneId"), forestZoneId.trim()));
        if (hasText(name)) spec = spec.and((root, query, cb) ->
            cb.like(cb.lower(root.get("name")), "%" + name.trim().toLowerCase() + "%"));
        if (plannedStartFrom != null) spec = spec.and((root, query, cb) ->
            cb.greaterThanOrEqualTo(root.get("plannedStartDate"), plannedStartFrom));
        if (plannedStartTo != null) spec = spec.and((root, query, cb) ->
            cb.lessThanOrEqualTo(root.get("plannedStartDate"), plannedStartTo));
        Page<RecoveryProject> result = projects.findAll(spec, pageRequest(page, size, sort));
        return PageResult.from(result);
    }

    public RecoveryProject findProject(UUID projectId) {
        return projects.findById(projectId).orElseThrow(() -> notFound("Recovery project", projectId));
    }

    @Transactional
    public RecoveryProject repairIncidentReference(UUID projectId, RepairIncidentReferenceRequest request, String actorId) {
        if (request == null) throw badRequest("Incident reference is required.");
        Long incidentId = positiveId(request.incidentId(), "incidentId");
        Long zoneId = positiveId(request.forestZoneId(), "forestZoneId");
        RecoveryProject project = projects.findForReferenceRepair(projectId)
            .orElseThrow(() -> notFound("Recovery project", projectId));
        if (isPositiveId(project.getIncidentId()) && isPositiveId(project.getForestZoneId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This project already has numeric references.");
        }
        incidentLookup.requireVerified(incidentId, zoneId);
        String previous = project.getIncidentId() + " / " + project.getForestZoneId();
        project.repairIncidentReference(incidentId.toString(), zoneId.toString());
        history.save(new RecoveryProjectHistory(projectId, "REFERENCE_REPAIRED", project.getStatus(), project.getStatus(),
            "Incident / zone: " + previous + " -> " + incidentId + " / " + zoneId, cleanActor(actorId), Instant.now()));
        return project;
    }

    @Transactional
    public RecoveryProject updateProject(UUID projectId, UpdateRecoveryProjectRequest request, String actorId) {
        requireProjectFields(request.name(), request.plannedStartDate(), request.targetCompletionDate());
        RecoveryProject project = findProject(projectId);
        List<String> changed = new ArrayList<>();
        if (!project.getName().equals(request.name().trim())) changed.add("name");
        if (!java.util.Objects.equals(project.getDescription(), cleanOptional(request.description()))) changed.add("description");
        if (!project.getPlannedStartDate().equals(request.plannedStartDate())) changed.add("plannedStartDate");
        if (!project.getTargetCompletionDate().equals(request.targetCompletionDate())) changed.add("targetCompletionDate");
        if (changed.isEmpty()) return project;
        ProjectStatus status = project.getStatus();
        project.updateDetails(request.name().trim(), cleanOptional(request.description()),
            request.plannedStartDate(), request.targetCompletionDate());
        RecoveryProject saved = projects.save(project);
        history.save(new RecoveryProjectHistory(projectId, "UPDATED", status, status,
            "Changed fields: " + String.join(", ", changed), cleanActor(actorId), Instant.now()));
        return saved;
    }

    @Transactional
    public void deleteProject(UUID projectId, String actorId) {
        RecoveryProject project = findProject(projectId);
        history.save(new RecoveryProjectHistory(projectId, "DELETED", project.getStatus(), null,
            "Recovery project deleted; associated planting records were removed.", cleanActor(actorId), Instant.now()));
        projects.delete(project);
    }

    @Transactional
    public RecoveryProject updateStatus(UUID projectId, ProjectStatus nextStatus, String reason, String actorId) {
        if (nextStatus == null) throw badRequest("status is required.");
        RecoveryProject project = findProject(projectId);
        ProjectStatus previous = project.getStatus();
        if (previous == nextStatus) return project;
        if (!previous.canTransitionTo(nextStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Invalid project status transition: " + previous + " -> " + nextStatus + ".");
        }
        project.changeStatus(nextStatus);
        RecoveryProject saved = projects.save(project);
        history.save(new RecoveryProjectHistory(projectId, "STATUS_CHANGED", previous, nextStatus,
            cleanOptional(reason), cleanActor(actorId), Instant.now()));
        return saved;
    }

    public List<RecoveryProjectHistory> findProjectHistory(UUID projectId) {
        List<RecoveryProjectHistory> result = history.findByProjectIdOrderByOccurredAtAsc(projectId);
        if (result.isEmpty() && !projects.existsById(projectId)) throw notFound("Recovery project", projectId);
        return result;
    }

    @Transactional
    public PlantingRecord addPlanting(UUID projectId, CreatePlantingRecordRequest request) {
        RecoveryProject project = findProject(projectId);
        validatePlanting(request.speciesId(), request.quantity(), request.plantedOn(), request.latitude(), request.longitude());
        PlantingRecord planting = new PlantingRecord(project, request.speciesId().trim(), request.quantity(),
            request.plantedOn(), request.latitude(), request.longitude(), cleanOptional(request.notes()), Instant.now());
        return plantings.save(planting);
    }

    public List<PlantingRecord> findPlantings(UUID projectId) {
        findProject(projectId);
        return plantings.findByProject_IdOrderByPlantedOnAsc(projectId);
    }

    public PageResult<PlantingRecord> searchPlantings(UUID projectId, String speciesId,
                                                       LocalDate plantedFrom, LocalDate plantedTo,
                                                       int page, int size, String sortBy, String direction) {
        findProject(projectId);
        validateDateRange(plantedFrom, plantedTo, "plantedFrom", "plantedTo");
        Sort sort = sort(sortBy, direction, PLANTING_SORT_FIELDS, "plantedOn");
        Specification<PlantingRecord> spec = (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
        if (hasText(speciesId)) spec = spec.and((root, query, cb) ->
            cb.equal(cb.lower(root.get("speciesId")), speciesId.trim().toLowerCase()));
        if (plantedFrom != null) spec = spec.and((root, query, cb) ->
            cb.greaterThanOrEqualTo(root.get("plantedOn"), plantedFrom));
        if (plantedTo != null) spec = spec.and((root, query, cb) ->
            cb.lessThanOrEqualTo(root.get("plantedOn"), plantedTo));
        return PageResult.from(plantings.findAll(spec, pageRequest(page, size, sort)));
    }

    public PlantingRecord findPlanting(UUID projectId, UUID plantingId) {
        findProject(projectId);
        return findPlantingEntity(projectId, plantingId);
    }

    @Transactional
    public PlantingRecord updatePlanting(UUID projectId, UUID plantingId, UpdatePlantingRecordRequest request) {
        PlantingRecord planting = findPlanting(projectId, plantingId);
        validatePlanting(request.speciesId(), request.quantity(), request.plantedOn(), request.latitude(), request.longitude());
        int largestInspected = inspections.findByPlantingRecord_IdOrderByInspectedOnDescCreatedAtDesc(plantingId)
            .stream().mapToInt(PlantingInspection::getInspectedQuantity).max().orElse(0);
        if (request.quantity() < largestInspected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "quantity cannot be lower than the number of plants already inspected.");
        }
        planting.updateDetails(request.speciesId().trim(), request.quantity(), request.plantedOn(),
            request.latitude(), request.longitude(), cleanOptional(request.notes()));
        return plantings.save(planting);
    }

    @Transactional
    public void deletePlanting(UUID projectId, UUID plantingId) {
        PlantingRecord planting = findPlanting(projectId, plantingId);
        if (!inspections.findByPlantingRecord_IdOrderByInspectedOnDescCreatedAtDesc(plantingId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A planting record with inspection history cannot be deleted; retain the field evidence.");
        }
        plantings.delete(planting);
    }

    @Transactional
    public PlantingInspection addInspection(UUID projectId, UUID plantingId,
                                            CreatePlantingInspectionRequest request, String inspectorId) {
        PlantingRecord planting = findPlanting(projectId, plantingId);
        validateInspection(request, planting);
        PlantingInspection inspection = new PlantingInspection(planting, request.inspectedOn(),
            request.inspectedQuantity(), request.aliveQuantity(), request.deadQuantity(),
            cleanOptional(request.notes()), cleanActor(inspectorId), Instant.now());
        return inspections.save(inspection);
    }

    public List<PlantingInspection> findInspections(UUID projectId, UUID plantingId) {
        findPlanting(projectId, plantingId);
        return inspections.findByPlantingRecord_IdOrderByInspectedOnDescCreatedAtDesc(plantingId);
    }

    public PlantingSurvivalSummary plantingSurvival(UUID projectId) {
        findProject(projectId);
        List<PlantingRecord> projectPlantings = plantings.findByProject_IdOrderByPlantedOnAsc(projectId);
        long planted = projectPlantings.stream().mapToLong(PlantingRecord::getQuantity).sum();
        Map<UUID, PlantingInspection> latest = new LinkedHashMap<>();
        for (PlantingInspection inspection : inspections.findByPlantingRecord_Project_IdOrderByInspectedOnDescCreatedAtDesc(projectId)) {
            latest.putIfAbsent(inspection.getPlantingRecordId(), inspection);
        }
        long inspected = latest.values().stream().mapToLong(PlantingInspection::getInspectedQuantity).sum();
        long alive = latest.values().stream().mapToLong(PlantingInspection::getAliveQuantity).sum();
        long dead = latest.values().stream().mapToLong(PlantingInspection::getDeadQuantity).sum();
        LocalDate asOf = latest.values().stream().map(PlantingInspection::getInspectedOn).max(LocalDate::compareTo).orElse(null);
        BigDecimal rate = inspected == 0 ? null : BigDecimal.valueOf(alive)
            .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(inspected), 2, RoundingMode.HALF_UP);
        return new PlantingSurvivalSummary(projectId, projectPlantings.size(), planted, inspected, alive, dead, rate, asOf);
    }

    public List<com.reverde.recovery.dto.DamageAssessmentResponse> findIncidentAssessments(UUID projectId) {
        RecoveryProject project = findProject(projectId);
        return incidents.getDamageAssessments(positiveId(project.getIncidentId(), "incidentId"));
    }

    public List<com.reverde.recovery.client.DamageAssessmentResponse> findDamageAssessments(UUID projectId) {
        RecoveryProject project = findProject(projectId);
        Long incidentId = positiveId(project.getIncidentId(), "incidentId");
        try {
            return incidentLookup.damageAssessments(incidentId);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This project has an invalid incident reference.");
            }
            throw exception;
        }
    }

    public IncidentContext findIncidentContext(UUID projectId) {
        RecoveryProject project = findProject(projectId);
        return incidentLookup.context(positiveId(project.getIncidentId(), "incidentId"),
            positiveId(project.getForestZoneId(), "forestZoneId"));
    }

    private PlantingRecord findPlantingEntity(UUID projectId, UUID plantingId) {
        return plantings.findByIdAndProject_Id(plantingId, projectId)
            .orElseThrow(() -> notFound("Planting record", plantingId));
    }

    private static void validateInspection(CreatePlantingInspectionRequest request, PlantingRecord planting) {
        if (request == null || request.inspectedOn() == null) throw badRequest("inspectedOn is required.");
        if (request.inspectedOn().isBefore(planting.getPlantedOn())) {
            throw badRequest("inspectedOn cannot be earlier than plantedOn.");
        }
        if (request.inspectedQuantity() <= 0 || request.inspectedQuantity() > planting.getQuantity()) {
            throw badRequest("inspectedQuantity must be positive and no greater than the planted quantity.");
        }
        if (request.aliveQuantity() < 0 || request.deadQuantity() < 0
            || (long) request.aliveQuantity() + request.deadQuantity() != request.inspectedQuantity()) {
            throw badRequest("aliveQuantity and deadQuantity must be nonnegative and sum to inspectedQuantity.");
        }
    }

    private static void validatePlanting(String speciesId, int quantity, LocalDate plantedOn,
                                         Double latitude, Double longitude) {
        requireText(speciesId, "speciesId");
        requireDate(plantedOn, "plantedOn");
        if (quantity <= 0) throw badRequest("quantity must be greater than zero.");
        if ((latitude == null) != (longitude == null)) throw badRequest("latitude and longitude must be supplied together.");
        if (latitude != null && (!Double.isFinite(latitude) || !Double.isFinite(longitude)
            || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
            throw badRequest("Coordinates are outside their valid ranges.");
        }
    }

    private static void requireProjectFields(String name, LocalDate start, LocalDate end) {
        requireText(name, "name");
        requireDate(start, "plannedStartDate");
        requireDate(end, "targetCompletionDate");
        if (end.isBefore(start)) throw badRequest("targetCompletionDate must be on or after plannedStartDate.");
    }

    private static boolean isPositiveId(String value) {
        try { return value != null && Long.parseLong(value.trim()) > 0; }
        catch (NumberFormatException exception) { return false; }
    }

    private static Long positiveId(String value, String field) {
        try {
            long id = Long.parseLong(value.trim());
            if (id > 0) return id;
        } catch (NumberFormatException | NullPointerException ignored) { }
        throw badRequest(field + " must be a positive numeric ID.");
    }

    private static Sort sort(String sortBy, String direction, Set<String> allowed, String defaultField) {
        String field = hasText(sortBy) ? sortBy.trim() : defaultField;
        if (!allowed.contains(field)) throw badRequest("Unsupported sortBy field: " + field + ".");
        Sort.Direction order;
        try { order = Sort.Direction.fromString(direction == null ? "asc" : direction); }
        catch (IllegalArgumentException exception) { throw badRequest("direction must be 'asc' or 'desc'."); }
        return Sort.by(order, field).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private static void validateDateRange(LocalDate from, LocalDate to, String fromName, String toName) {
        if (from != null && to != null && to.isBefore(from)) {
            throw badRequest(toName + " must be on or after " + fromName + ".");
        }
    }

    private static PageRequest pageRequest(int page, int size, Sort sort) {
        if (page < 0) throw badRequest("page must be zero or greater.");
        if (size < 1 || size > 100) throw badRequest("size must be between 1 and 100.");
        return PageRequest.of(page, size, sort);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) throw badRequest(field + " is required.");
    }

    private static void requireDate(LocalDate value, String field) {
        if (value == null) throw badRequest(field + " is required.");
    }

    private static boolean hasText(String value) { return value != null && !value.isBlank(); }
    private static String cleanOptional(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String cleanActor(String value) {
        if (!hasText(value)) return null;
        String actor = value.trim();
        return actor.length() > 100 ? actor.substring(0, 100) : actor;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String type, UUID id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " was not found.");
    }
}
