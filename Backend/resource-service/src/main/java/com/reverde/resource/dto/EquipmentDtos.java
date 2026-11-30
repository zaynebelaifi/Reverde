package com.reverde.resource.dto;

import com.reverde.resource.entity.EquipmentCondition;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Request and response bodies for equipment and inventory. */
public final class EquipmentDtos {

    private EquipmentDtos() { }

    @Schema(name = "EquipmentRequest")
    public record EquipmentRequest(
            @Schema(example = "1") @NotNull @Positive Long categoryId,
            @Schema(example = "Portable water pump") @NotBlank @Size(max = 150) String name,
            @Schema(example = "Petrol pump, 600 L/min") @Size(max = 500) String description,
            @Schema(description = "Units currently available in stock", example = "12")
            @NotNull @PositiveOrZero Integer quantity,
            @Schema(description = "Low-stock alert threshold", example = "3")
            @NotNull @PositiveOrZero Integer minimumStock,
            @Schema(example = "GOOD") @NotNull EquipmentCondition condition,
            @Schema(example = "Ain Draham depot") @Size(max = 150) String location) { }

    @Schema(name = "StockAdjustmentRequest",
            description = "Positive delta adds units (delivery), negative delta removes units (loss, write-off)")
    public record StockAdjustmentRequest(
            @Schema(example = "5") @NotNull Integer delta,
            @Schema(example = "Delivery from the regional warehouse") @Size(max = 255) String reason) { }

    @Schema(name = "EquipmentResponse")
    public record EquipmentResponse(
            Long id,
            Long categoryId,
            String categoryName,
            String name,
            String description,
            Integer quantity,
            Integer minimumStock,
            EquipmentCondition condition,
            String location,
            boolean lowStock,
            Instant createdAt,
            Instant updatedAt) { }

    @Schema(name = "CategoryStock")
    public record CategoryStock(String category, long equipmentItems, long availableUnits) { }

    @Schema(name = "InventoryStats")
    public record InventoryStats(
            long equipmentItems,
            long availableUnits,
            long allocatedUnits,
            long activeAllocations,
            long lowStockItems,
            List<CategoryStock> byCategory,
            Map<EquipmentCondition, Long> byCondition) { }
}
