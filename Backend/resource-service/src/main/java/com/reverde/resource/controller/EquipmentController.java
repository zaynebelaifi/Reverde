package com.reverde.resource.controller;

import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.EquipmentDtos.EquipmentRequest;
import com.reverde.resource.dto.EquipmentDtos.EquipmentResponse;
import com.reverde.resource.dto.EquipmentDtos.InventoryStats;
import com.reverde.resource.dto.EquipmentDtos.StockAdjustmentRequest;
import com.reverde.resource.entity.EquipmentCondition;
import com.reverde.resource.service.EquipmentService;
import com.reverde.resource.service.ResourceAllocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/equipment")
@Tag(name = "Equipment", description = "Equipment inventory, stock levels and low-stock alerts")
public class EquipmentController {

    private final EquipmentService service;
    private final ResourceAllocationService allocationService;

    public EquipmentController(EquipmentService service, ResourceAllocationService allocationService) {
        this.service = service;
        this.allocationService = allocationService;
    }

    @GetMapping
    @Operation(summary = "Search equipment (paginated)",
            description = "All filters are optional. Example: ?categoryId=1&condition=GOOD&page=0&size=10&sort=name,asc")
    public Page<EquipmentResponse> search(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) EquipmentCondition condition,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean lowStock,
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.search(name, categoryId, condition, location, lowStock, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one equipment item")
    public EquipmentResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Add equipment to the inventory")
    public ResponseEntity<EquipmentResponse> create(@Valid @RequestBody EquipmentRequest request) {
        EquipmentResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an equipment item")
    public EquipmentResponse update(@PathVariable Long id, @Valid @RequestBody EquipmentRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an equipment item", description = "409 if it has allocation history")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stock")
    @Operation(summary = "Adjust the stock",
            description = "Positive delta = delivery, negative delta = loss or write-off. 409 if stock would become negative.")
    public EquipmentResponse adjustStock(@PathVariable Long id, @Valid @RequestBody StockAdjustmentRequest request) {
        return service.adjustStock(id, request);
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Equipment at or below its minimum stock")
    public List<EquipmentResponse> lowStock() {
        return service.findLowStock();
    }

    @GetMapping("/stats")
    @Operation(summary = "Inventory dashboard: units available and allocated, low stock, per category and condition")
    public InventoryStats stats() {
        return service.stats();
    }

    @GetMapping("/{id}/allocations")
    @Operation(summary = "Allocation history of one equipment item")
    public Page<AllocationResponse> allocations(
            @PathVariable Long id,
            @ParameterObject @PageableDefault(size = 20, sort = "allocatedOn", direction = Sort.Direction.DESC) Pageable pageable) {
        service.findById(id);
        return allocationService.search(id, null, null, pageable);
    }
}
