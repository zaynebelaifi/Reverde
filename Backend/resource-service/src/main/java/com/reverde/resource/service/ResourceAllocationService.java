package com.reverde.resource.service;

import com.reverde.resource.client.RecoveryProjectClient;
import com.reverde.resource.dto.AllocationDtos.AllocationRequest;
import com.reverde.resource.dto.AllocationDtos.AllocationResponse;
import com.reverde.resource.dto.AllocationDtos.AllocationUpdateRequest;
import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.entity.Equipment;
import com.reverde.resource.entity.ResourceAllocation;
import com.reverde.resource.event.ResourceEvents.ResourceAllocated;
import com.reverde.resource.exception.BusinessConflictException;
import com.reverde.resource.exception.InsufficientStockException;
import com.reverde.resource.exception.ResourceNotFoundException;
import com.reverde.resource.mapper.ResourceMapper;
import com.reverde.resource.repository.EquipmentRepository;
import com.reverde.resource.repository.ResourceAllocationRepository;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Allocation workflow (diagrams 15 and 16):
 * check the recovery project, lock the equipment row, check the stock, reserve it,
 * save the allocation and publish ResourceAllocated after commit.
 */
@Service
@Transactional(readOnly = true)
public class ResourceAllocationService {

    private static final Logger log = LoggerFactory.getLogger(ResourceAllocationService.class);

    private final ResourceAllocationRepository allocations;
    private final EquipmentRepository equipment;
    private final EquipmentService equipmentService;
    private final RecoveryProjectClient recoveryProjects;
    private final ApplicationEventPublisher events;

    public ResourceAllocationService(ResourceAllocationRepository allocations, EquipmentRepository equipment,
                                     EquipmentService equipmentService, RecoveryProjectClient recoveryProjects,
                                     ApplicationEventPublisher events) {
        this.allocations = allocations;
        this.equipment = equipment;
        this.equipmentService = equipmentService;
        this.recoveryProjects = recoveryProjects;
        this.events = events;
    }

    /** Paginated search; every filter is optional. The text is looked for in the equipment name and the notes. */
    public Page<AllocationResponse> search(Long equipmentId, UUID recoveryProjectId, AllocationStatus status,
                                           String text, Pageable pageable) {
        Specification<ResourceAllocation> spec = Specification.where(null);
        if (StringUtils.hasText(text)) {
            String pattern = "%" + text.trim().toLowerCase() + "%";
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("equipment").get("name")), pattern),
                    cb.like(cb.lower(root.get("notes")), pattern)));
        }
        if (equipmentId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("equipment").get("id"), equipmentId));
        }
        if (recoveryProjectId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("recoveryProjectId"), recoveryProjectId));
        }
        if (status != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        return allocations.findAll(spec, pageable).map(ResourceMapper::toResponse);
    }

    public AllocationResponse findById(Long id) {
        return ResourceMapper.toResponse(get(id));
    }

    @Transactional
    public AllocationResponse allocate(AllocationRequest request) {
        // 1. Remote check first, so the row lock below is never held during a network call.
        recoveryProjects.assertProjectExists(request.recoveryProjectId());

        // 2. Lock the equipment row and check availability.
        Equipment item = lockEquipment(request.equipmentId());
        assertAllocatable(item);
        if (!item.hasAvailable(request.quantity())) {
            throw new InsufficientStockException(item.getId(), item.getQuantity(), request.quantity());
        }

        // 3. Reserve stock and save the allocation in the same transaction.
        boolean wasLow = item.isLowStock();
        item.reserve(request.quantity());
        LocalDate allocatedOn = request.allocatedOn() != null ? request.allocatedOn() : LocalDate.now();
        ResourceAllocation saved = allocations.save(new ResourceAllocation(item, request.recoveryProjectId(),
                request.quantity(), allocatedOn, request.notes()));
        log.info("Allocation {}: {} unit(s) of equipment {} to recovery project {}", saved.getId(),
                saved.getQuantity(), item.getId(), saved.getRecoveryProjectId());

        // 4. Events are delivered after commit (see ResourceEventPublisher).
        events.publishEvent(ResourceAllocated.of(saved.getId(), item.getId(), item.getName(),
                saved.getRecoveryProjectId(), saved.getQuantity()));
        equipmentService.notifyIfLowStock(item, wasLow);
        return ResourceMapper.toResponse(saved);
    }

    /** Changes an ACTIVE allocation; the stock difference is reserved or released. */
    @Transactional
    public AllocationResponse update(Long id, AllocationUpdateRequest request) {
        ResourceAllocation allocation = get(id);
        assertActive(allocation, "updated");
        if (!Objects.equals(allocation.getRecoveryProjectId(), request.recoveryProjectId())) {
            recoveryProjects.assertProjectExists(request.recoveryProjectId());
        }
        Equipment item = lockEquipment(allocation.getEquipment().getId());
        boolean wasLow = item.isLowStock();
        int delta = request.quantity() - allocation.getQuantity();
        if (delta > 0) {
            assertAllocatable(item);
            if (!item.hasAvailable(delta)) {
                throw new InsufficientStockException(item.getId(), item.getQuantity(), delta);
            }
            item.reserve(delta);
        } else if (delta < 0) {
            item.release(-delta);
        }
        allocation.setQuantity(request.quantity());
        allocation.setRecoveryProjectId(request.recoveryProjectId());
        allocation.setAllocatedOn(request.allocatedOn());
        allocation.setNotes(request.notes());
        equipmentService.notifyIfLowStock(item, wasLow);
        return ResourceMapper.toResponse(allocations.saveAndFlush(allocation));
    }

    /** The equipment came back: units return to stock. */
    @Transactional
    public AllocationResponse markReturned(Long id) {
        ResourceAllocation allocation = get(id);
        assertActive(allocation, "returned");
        lockEquipment(allocation.getEquipment().getId()).release(allocation.getQuantity());
        allocation.markReturned(LocalDate.now());
        return ResourceMapper.toResponse(allocations.saveAndFlush(allocation));
    }

    /** The allocation is cancelled before use: units return to stock. */
    @Transactional
    public AllocationResponse cancel(Long id) {
        ResourceAllocation allocation = get(id);
        assertActive(allocation, "cancelled");
        lockEquipment(allocation.getEquipment().getId()).release(allocation.getQuantity());
        allocation.markCancelled();
        return ResourceMapper.toResponse(allocations.saveAndFlush(allocation));
    }

    /** Only closed (RETURNED or CANCELLED) allocations can be deleted, so stock is never lost. */
    @Transactional
    public void delete(Long id) {
        ResourceAllocation allocation = get(id);
        if (allocation.isActive()) {
            throw new BusinessConflictException("Allocation " + id
                    + " is ACTIVE. Return or cancel it before deleting it.");
        }
        allocations.delete(allocation);
    }

    private ResourceAllocation get(Long id) {
        return allocations.findWithEquipmentById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation", id));
    }

    private Equipment lockEquipment(Long equipmentId) {
        return equipment.findByIdForUpdate(equipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment", equipmentId));
    }

    private static void assertAllocatable(Equipment item) {
        if (!item.getCondition().isAllocatable()) {
            throw new BusinessConflictException("Equipment " + item.getId() + " is " + item.getCondition()
                    + " and cannot be allocated");
        }
    }

    private static void assertActive(ResourceAllocation allocation, String action) {
        if (allocation.getStatus() != AllocationStatus.ACTIVE) {
            throw new BusinessConflictException("Allocation " + allocation.getId() + " is "
                    + allocation.getStatus() + " and cannot be " + action);
        }
    }
}
