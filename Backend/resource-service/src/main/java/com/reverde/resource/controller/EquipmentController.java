package com.reverde.resource.controller;

import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.EquipmentDtos.EquipmentRequest;
import com.reverde.resource.dto.EquipmentDtos.EquipmentResponse;
import com.reverde.resource.dto.EquipmentDtos.InventoryStats;
import com.reverde.resource.dto.EquipmentDtos.StockAdjustmentRequest;
import com.reverde.resource.entity.EquipmentCondition;
import com.reverde.resource.export.PdfReport;
import com.reverde.resource.export.ResourceExportService;
import com.reverde.resource.service.EquipmentService;
import com.reverde.resource.service.ResourceAllocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.SortDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/equipment")
@Tag(name = "Equipment", description = "Equipment inventory, stock levels and low-stock alerts")
public class EquipmentController {

    private final EquipmentService service;
    private final ResourceAllocationService allocationService;
    private final ResourceExportService export;

    public EquipmentController(EquipmentService service, ResourceAllocationService allocationService,
                               ResourceExportService export) {
        this.service = service;
        this.allocationService = allocationService;
        this.export = export;
    }

    @GetMapping
    @Operation(summary = "Search equipment (paginated)",
            description = "All filters are optional. Example: ?categoryId=1&condition=GOOD&page=0&size=10&sort=name,asc")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid filter, page or sort value")
    public Page<EquipmentResponse> search(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) EquipmentCondition condition,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean lowStock,
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.search(name, categoryId, condition, location, lowStock, pageable);
    }

    @GetMapping(value = "/export", produces = "application/pdf")
    @Operation(summary = "Download the equipment list as a PDF",
            description = "Same filters and sort as the search, with every page of the result.")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
            schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Invalid filter or sort value")
    @Parameter(name = "sort", in = ParameterIn.QUERY, description = "Field of the equipment, such as name or quantity, then ,asc or ,desc",
            example = "quantity,asc", schema = @Schema(type = "string"))
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) EquipmentCondition condition,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean lowStock,
            @Parameter(hidden = true) @SortDefault("name") Sort sort) {
        return PdfReport.download("equipment.pdf",
                export.equipment(name, categoryId, condition, location, lowStock, sort));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one equipment item")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Equipment not found")
    public EquipmentResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Add equipment to the inventory")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Category not found")
    public ResponseEntity<EquipmentResponse> create(@Valid @RequestBody EquipmentRequest request) {
        EquipmentResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an equipment item")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Equipment or category not found")
    @ApiResponse(responseCode = "409", description = "Changed by another request: reload it")
    public EquipmentResponse update(@PathVariable Long id, @Valid @RequestBody EquipmentRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an equipment item", description = "409 if it has allocation history")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Equipment not found")
    @ApiResponse(responseCode = "409", description = "The equipment has allocation history")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stock")
    @Operation(summary = "Adjust the stock",
            description = "Positive delta = delivery, negative delta = loss or write-off. 409 if stock would become negative.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Equipment not found")
    @ApiResponse(responseCode = "409", description = "The stock would become negative")
    public EquipmentResponse adjustStock(@PathVariable Long id, @Valid @RequestBody StockAdjustmentRequest request) {
        return service.adjustStock(id, request);
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Equipment at or below its minimum stock")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public List<EquipmentResponse> lowStock() {
        return service.findLowStock();
    }

    @GetMapping("/stats")
    @Operation(summary = "Inventory dashboard: units available and allocated, low stock, per category and condition")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public InventoryStats stats() {
        return service.stats();
    }

    @GetMapping("/{id}/allocations")
    @Operation(summary = "Allocation history of one equipment item")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid filter, page or sort value")
    @ApiResponse(responseCode = "404", description = "Equipment not found")
    public Page<AllocationResponse> allocations(
            @PathVariable Long id,
            @ParameterObject @PageableDefault(size = 20, sort = "allocatedOn", direction = Sort.Direction.DESC) Pageable pageable) {
        service.findById(id);
        return allocationService.search(id, null, null, null, pageable);
    }
}
