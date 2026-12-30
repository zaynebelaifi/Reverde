package com.reverde.resource.controller;

import com.reverde.resource.dto.AllocationDtos.AllocationRequest;
import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.AllocationDtos.AllocationUpdateRequest;
import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.export.PdfReport;
import com.reverde.resource.export.ResourceExportService;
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
import java.util.UUID;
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
@RequestMapping("/api/resource-allocations")
@Tag(name = "Resource allocations", description = "Allocate equipment to recovery projects, return or cancel it")
public class ResourceAllocationController {

    private final ResourceAllocationService service;
    private final ResourceExportService export;

    public ResourceAllocationController(ResourceAllocationService service, ResourceExportService export) {
        this.service = service;
        this.export = export;
    }

    @GetMapping
    @Operation(summary = "Search allocations (paginated)",
            description = "Filter by equipmentId, recoveryProjectId and status, and search the equipment name and notes, "
                    + "e.g. ?search=pump&status=ACTIVE&sort=allocatedOn,desc")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid filter, page or sort value")
    public Page<AllocationResponse> search(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) UUID recoveryProjectId,
            @RequestParam(required = false) AllocationStatus status,
            @RequestParam(required = false) String search,
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(equipmentId, recoveryProjectId, status, search, pageable);
    }

    @GetMapping(value = "/export", produces = "application/pdf")
    @Operation(summary = "Download the allocations as a PDF",
            description = "Same filters, search and sort as the list, with every page of the result.")
    @ApiResponse(responseCode = "200", description = "PDF file", content = @Content(mediaType = "application/pdf",
            schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "400", description = "Invalid filter or sort value")
    @Parameter(name = "sort", in = ParameterIn.QUERY, description = "Field of the allocation, such as id, allocatedOn, quantity, status or equipment.name, then ,asc or ,desc",
            example = "allocatedOn,desc", schema = @Schema(type = "string"))
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) UUID recoveryProjectId,
            @RequestParam(required = false) AllocationStatus status,
            @RequestParam(required = false) String search,
            @Parameter(hidden = true) @SortDefault(sort = "id", direction = Sort.Direction.DESC) Sort sort) {
        return PdfReport.download("allocations.pdf",
                export.allocations(equipmentId, recoveryProjectId, status, search, sort));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one allocation")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Allocation not found")
    public AllocationResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Allocate equipment",
            description = "Synchronous step: when recoveryProjectId is given, the project is checked in recovery-service "
                    + "(REST through Eureka) before stock is reserved. Asynchronous step: ResourceAllocated is published "
                    + "to RabbitMQ after commit. 404 if the equipment or recovery project is unknown, "
                    + "409 if stock is insufficient or the equipment is not usable, 503 if recovery-service is down.")
    @ApiResponse(responseCode = "201", description = "Created: the Location header gives its address", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Equipment or recovery project not found")
    @ApiResponse(responseCode = "409", description = "Not enough stock, or the equipment is not usable")
    @ApiResponse(responseCode = "503", description = "recovery-service is unavailable: nothing is reserved")
    public ResponseEntity<AllocationResponse> allocate(@Valid @RequestBody AllocationRequest request) {
        AllocationResponse created = service.allocate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an ACTIVE allocation", description = "The quantity difference is reserved or released")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "404", description = "Allocation or recovery project not found")
    @ApiResponse(responseCode = "409", description = "Not enough stock, or the allocation is closed")
    @ApiResponse(responseCode = "503", description = "recovery-service is unavailable: nothing is changed")
    public AllocationResponse update(@PathVariable Long id, @Valid @RequestBody AllocationUpdateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Mark an allocation as RETURNED", description = "The units go back to stock")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Allocation not found")
    @ApiResponse(responseCode = "409", description = "The allocation is already closed")
    public AllocationResponse markReturned(@PathVariable Long id) {
        return service.markReturned(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an allocation", description = "The units go back to stock")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Allocation not found")
    @ApiResponse(responseCode = "409", description = "The allocation is already closed")
    public AllocationResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a closed allocation", description = "409 if the allocation is still ACTIVE")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Allocation not found")
    @ApiResponse(responseCode = "409", description = "The allocation is still ACTIVE")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
