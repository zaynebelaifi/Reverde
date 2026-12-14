package com.reverde.resource.controller;

import com.reverde.resource.dto.AllocationDtos.AllocationRequest;
import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.AllocationDtos.AllocationUpdateRequest;
import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.service.ResourceAllocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/resource-allocations")
@Tag(name = "Resource allocations", description = "Allocate equipment to recovery projects, return or cancel it")
public class ResourceAllocationController {

    private final ResourceAllocationService service;

    public ResourceAllocationController(ResourceAllocationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Search allocations (paginated)",
            description = "Filter by equipmentId, recoveryProjectId and status, e.g. ?recoveryProjectId={uuid}&status=ACTIVE")
    public Page<AllocationResponse> search(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) UUID recoveryProjectId,
            @RequestParam(required = false) AllocationStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(equipmentId, recoveryProjectId, status, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one allocation")
    public AllocationResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Allocate equipment",
            description = "Synchronous step: when recoveryProjectId is given, the project is checked in recovery-service "
                    + "(REST through Eureka) before stock is reserved. Asynchronous step: ResourceAllocated is published "
                    + "to RabbitMQ after commit. 404 if the equipment or recovery project is unknown, "
                    + "409 if stock is insufficient or the equipment is not usable, 503 if recovery-service is down.")
    public ResponseEntity<AllocationResponse> allocate(@Valid @RequestBody AllocationRequest request) {
        AllocationResponse created = service.allocate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an ACTIVE allocation", description = "The quantity difference is reserved or released")
    public AllocationResponse update(@PathVariable Long id, @Valid @RequestBody AllocationUpdateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Mark an allocation as RETURNED", description = "The units go back to stock")
    public AllocationResponse markReturned(@PathVariable Long id) {
        return service.markReturned(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an allocation", description = "The units go back to stock")
    public AllocationResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a closed allocation", description = "409 if the allocation is still ACTIVE")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
