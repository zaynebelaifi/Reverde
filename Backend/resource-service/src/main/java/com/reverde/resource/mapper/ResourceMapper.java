package com.reverde.resource.mapper;

import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.CategoryDtos.CategoryResponse;
import com.reverde.resource.dto.EquipmentDtos.EquipmentResponse;
import com.reverde.resource.entity.Equipment;
import com.reverde.resource.entity.ResourceAllocation;
import com.reverde.resource.entity.ResourceCategory;

/** Converts entities to API responses so JPA entities never leave the service layer. */
public final class ResourceMapper {

    private ResourceMapper() { }

    public static CategoryResponse toResponse(ResourceCategory c, long equipmentCount) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), equipmentCount,
                c.getCreatedAt(), c.getUpdatedAt());
    }

    public static EquipmentResponse toResponse(Equipment e) {
        return new EquipmentResponse(e.getId(), e.getCategory().getId(), e.getCategory().getName(),
                e.getName(), e.getDescription(), e.getQuantity(), e.getMinimumStock(), e.getCondition(),
                e.getLocation(), e.isLowStock(), e.getCreatedAt(), e.getUpdatedAt());
    }

    public static AllocationResponse toResponse(ResourceAllocation a) {
        return new AllocationResponse(a.getId(), a.getEquipment().getId(), a.getEquipment().getName(),
                a.getRecoveryProjectId(), a.getQuantity(), a.getAllocatedOn(), a.getReturnedOn(),
                a.getStatus(), a.getNotes(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
