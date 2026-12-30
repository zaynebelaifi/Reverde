package com.reverde.resource.export;

import com.reverde.resource.dto.RecoveryProjectDtos.RecoveryProjectRefResponse;
import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.entity.EquipmentCondition;
import com.reverde.resource.export.PdfReport.Column;
import com.reverde.resource.service.EquipmentService;
import com.reverde.resource.service.RecoveryProjectRefService;
import com.reverde.resource.service.ResourceAllocationService;
import com.reverde.resource.service.ResourceCategoryService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/** PDF of the lists, with the same filters and sort as the JSON lists. Project names come from the RabbitMQ read model. */
@Service
public class ResourceExportService {

    private final EquipmentService equipment;
    private final ResourceAllocationService allocations;
    private final ResourceCategoryService categories;
    private final RecoveryProjectRefService projects;

    public ResourceExportService(EquipmentService equipment, ResourceAllocationService allocations,
                                 ResourceCategoryService categories, RecoveryProjectRefService projects) {
        this.equipment = equipment;
        this.allocations = allocations;
        this.categories = categories;
        this.projects = projects;
    }

    public byte[] equipment(String name, Long categoryId, EquipmentCondition condition, String location,
                            Boolean lowStock, Sort sort) {
        List<List<String>> rows = equipment
                .search(name, categoryId, condition, location, lowStock, everyRecord(sort)).stream()
                .map(e -> Arrays.asList(e.name(), e.categoryName(), label(e.condition()), e.location(),
                        String.valueOf(e.quantity()), String.valueOf(e.minimumStock()), e.lowStock() ? "LOW" : "OK"))
                .toList();
        String category = categoryId == null ? null : categories.findById(categoryId).name();
        return PdfReport.table("Equipment inventory",
                filters("Name", name, "Category", category, "Condition", condition == null ? null : label(condition),
                        "Location", location, "Low stock", lowStock == null ? null : lowStock ? "yes" : "no"),
                List.of(new Column("Equipment", 4), new Column("Category", 3), new Column("Condition", 2),
                        new Column("Location", 3), new Column("Units", 1.2f), new Column("Minimum", 1.4f),
                        new Column("Stock", 1.2f)), rows);
    }

    public byte[] allocations(Long equipmentId, UUID recoveryProjectId, AllocationStatus status, String search, Sort sort) {
        Map<UUID, String> names = projects.findAll().stream()
                .collect(Collectors.toMap(RecoveryProjectRefResponse::id, RecoveryProjectRefResponse::name));
        List<List<String>> rows = allocations
                .search(equipmentId, recoveryProjectId, status, search, everyRecord(sort)).stream()
                .map(a -> Arrays.asList(String.valueOf(a.id()), a.equipmentName(), project(a.recoveryProjectId(), names),
                        String.valueOf(a.quantity()), a.allocatedOn().toString(),
                        a.returnedOn() == null ? null : a.returnedOn().toString(), label(a.status()), a.notes()))
                .toList();
        String item = equipmentId == null ? null : equipment.findById(equipmentId).name();
        return PdfReport.table("Resource allocations",
                filters("Search", search, "Equipment", item,
                        "Project", recoveryProjectId == null ? null : project(recoveryProjectId, names),
                        "Status", status == null ? null : label(status)),
                List.of(new Column("No.", 1), new Column("Equipment", 3), new Column("Recovery project", 3),
                        new Column("Units", 1.1f), new Column("Allocated", 1.7f), new Column("Returned", 1.7f),
                        new Column("Status", 1.6f), new Column("Notes", 3)), rows);
    }

    public byte[] categories(String search, String sort) {
        List<List<String>> rows = categories.findAll(search, sort).stream()
                .map(c -> Arrays.asList(c.name(), c.description(), String.valueOf(c.equipmentCount()))).toList();
        return PdfReport.table("Equipment categories", filters("Search", search),
                List.of(new Column("Category", 3), new Column("Description", 7), new Column("Equipment items", 2)), rows);
    }

    /** One page that holds everything. Pageable.unpaged(sort) would lose the sort in this Spring Data version. */
    private static Pageable everyRecord(Sort sort) {
        return PageRequest.of(0, Integer.MAX_VALUE, sort);
    }

    private static String project(UUID id, Map<UUID, String> names) {
        return id == null ? null : names.getOrDefault(id, "Project " + id.toString().substring(0, 8));
    }

    private static String label(Enum<?> value) {
        String text = value.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** "Name: pump, Low stock: yes" from name and value pairs, without the empty ones. */
    private static String filters(Object... pairs) {
        List<String> used = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1] != null && !pairs[i + 1].toString().isBlank()) {
                used.add(pairs[i] + ": " + pairs[i + 1].toString().trim());
            }
        }
        return String.join(", ", used);
    }
}
