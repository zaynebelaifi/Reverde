package com.reverde.resource.service;

import com.reverde.resource.dto.EquipmentDtos.CategoryStock;
import com.reverde.resource.dto.EquipmentDtos.EquipmentRequest;
import com.reverde.resource.dto.EquipmentDtos.EquipmentResponse;
import com.reverde.resource.dto.EquipmentDtos.InventoryStats;
import com.reverde.resource.dto.EquipmentDtos.StockAdjustmentRequest;
import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.entity.Equipment;
import com.reverde.resource.entity.EquipmentCondition;
import com.reverde.resource.entity.ResourceCategory;
import com.reverde.resource.event.ResourceEvents.LowStockDetected;
import com.reverde.resource.exception.BusinessConflictException;
import com.reverde.resource.exception.ResourceNotFoundException;
import com.reverde.resource.mapper.ResourceMapper;
import com.reverde.resource.repository.EquipmentRepository;
import com.reverde.resource.repository.ResourceAllocationRepository;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class EquipmentService {

    private static final Logger log = LoggerFactory.getLogger(EquipmentService.class);

    private final EquipmentRepository equipment;
    private final ResourceAllocationRepository allocations;
    private final ResourceCategoryService categoryService;
    private final ApplicationEventPublisher events;

    public EquipmentService(EquipmentRepository equipment, ResourceAllocationRepository allocations,
                            ResourceCategoryService categoryService, ApplicationEventPublisher events) {
        this.equipment = equipment;
        this.allocations = allocations;
        this.categoryService = categoryService;
        this.events = events;
    }

    /** Paginated search; every filter is optional. */
    public Page<EquipmentResponse> search(String name, Long categoryId, EquipmentCondition condition,
                                          String location, Boolean lowStock, Pageable pageable) {
        Specification<Equipment> spec = Specification.where(null);
        if (StringUtils.hasText(name)) {
            String pattern = "%" + name.trim().toLowerCase() + "%";
            spec = spec.and((root, q, cb) -> cb.like(cb.lower(root.get("name")), pattern));
        }
        if (categoryId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("category").get("id"), categoryId));
        }
        if (condition != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("condition"), condition));
        }
        if (StringUtils.hasText(location)) {
            String pattern = "%" + location.trim().toLowerCase() + "%";
            spec = spec.and((root, q, cb) -> cb.like(cb.lower(root.get("location")), pattern));
        }
        if (Boolean.TRUE.equals(lowStock)) {
            spec = spec.and((root, q, cb) -> cb.le(root.get("quantity"), root.get("minimumStock")));
        } else if (Boolean.FALSE.equals(lowStock)) {
            spec = spec.and((root, q, cb) -> cb.gt(root.get("quantity"), root.get("minimumStock")));
        }
        return equipment.findAll(spec, pageable).map(ResourceMapper::toResponse);
    }

    public EquipmentResponse findById(Long id) {
        return ResourceMapper.toResponse(getWithCategory(id));
    }

    public List<EquipmentResponse> findLowStock() {
        return equipment.findLowStock().stream().map(ResourceMapper::toResponse).toList();
    }

    @Transactional
    public EquipmentResponse create(EquipmentRequest request) {
        ResourceCategory category = categoryService.get(request.categoryId());
        Equipment saved = equipment.save(new Equipment(category, request.name().trim(), request.description(),
                request.quantity(), request.minimumStock(), request.condition(), request.location()));
        log.info("Equipment {} created with {} unit(s)", saved.getId(), saved.getQuantity());
        notifyIfLowStock(saved, false);
        return ResourceMapper.toResponse(saved);
    }

    @Transactional
    public EquipmentResponse update(Long id, EquipmentRequest request) {
        Equipment item = getWithCategory(id);
        boolean wasLow = item.isLowStock();
        if (!item.getCategory().getId().equals(request.categoryId())) {
            item.setCategory(categoryService.get(request.categoryId()));
        }
        item.setName(request.name().trim());
        item.setDescription(request.description());
        item.setQuantity(request.quantity());
        item.setMinimumStock(request.minimumStock());
        item.setCondition(request.condition());
        item.setLocation(request.location());
        Equipment saved = equipment.saveAndFlush(item);
        notifyIfLowStock(saved, wasLow);
        return ResourceMapper.toResponse(saved);
    }

    /** Adds (delivery) or removes (loss, write-off) units under a row lock. */
    @Transactional
    public EquipmentResponse adjustStock(Long id, StockAdjustmentRequest request) {
        if (request.delta() == 0) {
            throw new IllegalArgumentException("delta must not be 0");
        }
        Equipment item = equipment.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment", id));
        boolean wasLow = item.isLowStock();
        int newQuantity = item.getQuantity() + request.delta();
        if (newQuantity < 0) {
            throw new BusinessConflictException("Cannot remove " + (-request.delta()) + " unit(s): only "
                    + item.getQuantity() + " available for equipment " + id);
        }
        item.setQuantity(newQuantity);
        log.info("Stock of equipment {} adjusted by {} ({}) -> {}", id, request.delta(),
                request.reason() == null ? "no reason given" : request.reason(), newQuantity);
        notifyIfLowStock(item, wasLow);
        return ResourceMapper.toResponse(equipment.saveAndFlush(item));
    }

    @Transactional
    public void delete(Long id) {
        Equipment item = equipment.findById(id).orElseThrow(() -> new ResourceNotFoundException("Equipment", id));
        if (allocations.existsByEquipmentId(id)) {
            throw new BusinessConflictException("Equipment " + id
                    + " has allocation history and cannot be deleted. Set its condition to OUT_OF_SERVICE instead.");
        }
        equipment.delete(item);
    }

    public InventoryStats stats() {
        List<CategoryStock> byCategory = equipment.statsByCategory().stream()
                .map(r -> new CategoryStock((String) r[0], ((Number) r[1]).longValue(), ((Number) r[2]).longValue()))
                .toList();
        Map<EquipmentCondition, Long> byCondition = new EnumMap<>(EquipmentCondition.class);
        for (EquipmentCondition c : EquipmentCondition.values()) {
            byCondition.put(c, 0L);
        }
        equipment.countByCondition().forEach(r -> byCondition.put((EquipmentCondition) r[0], ((Number) r[1]).longValue()));
        return new InventoryStats(
                equipment.count(),
                equipment.sumAvailableUnits(),
                allocations.sumQuantityByStatus(AllocationStatus.ACTIVE),
                allocations.countByStatus(AllocationStatus.ACTIVE),
                equipment.countLowStock(),
                byCategory,
                byCondition);
    }

    Equipment getWithCategory(Long id) {
        return equipment.findWithCategoryById(id).orElseThrow(() -> new ResourceNotFoundException("Equipment", id));
    }

    /** Publishes LowStockDetected when an item crosses its threshold (not on every change while already low). */
    void notifyIfLowStock(Equipment item, boolean wasLowBefore) {
        if (item.isLowStock() && !wasLowBefore) {
            events.publishEvent(LowStockDetected.of(item.getId(), item.getName(), item.getQuantity(),
                    item.getMinimumStock()));
        }
    }
}
