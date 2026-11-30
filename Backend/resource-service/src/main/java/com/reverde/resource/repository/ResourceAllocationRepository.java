package com.reverde.resource.repository;

import com.reverde.resource.entity.AllocationStatus;
import com.reverde.resource.entity.ResourceAllocation;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResourceAllocationRepository
        extends JpaRepository<ResourceAllocation, Long>, JpaSpecificationExecutor<ResourceAllocation> {

    @Override
    @EntityGraph(attributePaths = "equipment")
    Page<ResourceAllocation> findAll(Specification<ResourceAllocation> spec, Pageable pageable);

    @EntityGraph(attributePaths = "equipment")
    @Query("select a from ResourceAllocation a where a.id = :id")
    Optional<ResourceAllocation> findWithEquipmentById(@Param("id") Long id);

    boolean existsByEquipmentId(Long equipmentId);

    long countByStatus(AllocationStatus status);

    @Query("select coalesce(sum(a.quantity), 0) from ResourceAllocation a where a.status = :status")
    long sumQuantityByStatus(@Param("status") AllocationStatus status);
}
