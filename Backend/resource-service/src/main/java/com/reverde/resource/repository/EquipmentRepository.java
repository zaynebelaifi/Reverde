package com.reverde.resource.repository;

import com.reverde.resource.entity.Equipment;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EquipmentRepository extends JpaRepository<Equipment, Long>, JpaSpecificationExecutor<Equipment> {

    /** Loads the category in the same query to avoid N+1 selects when listing equipment. */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Equipment> findAll(Specification<Equipment> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    @Query("select e from Equipment e where e.id = :id")
    Optional<Equipment> findWithCategoryById(@Param("id") Long id);

    /**
     * Locks the equipment row (SELECT ... FOR UPDATE) while stock is reserved or released,
     * so two concurrent allocations can never take more units than are available.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Equipment e where e.id = :id")
    Optional<Equipment> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "category")
    @Query("select e from Equipment e where e.quantity <= e.minimumStock order by e.quantity asc, e.name asc")
    List<Equipment> findLowStock();

    boolean existsByCategoryId(Long categoryId);

    long countByCategoryId(Long categoryId);

    @Query("select coalesce(sum(e.quantity), 0) from Equipment e")
    long sumAvailableUnits();

    @Query("select count(e) from Equipment e where e.quantity <= e.minimumStock")
    long countLowStock();

    @Query("""
            select c.name, count(e), coalesce(sum(e.quantity), 0)
            from ResourceCategory c left join Equipment e on e.category = c
            group by c.name order by c.name""")
    List<Object[]> statsByCategory();

    @Query("select e.condition, count(e) from Equipment e group by e.condition")
    List<Object[]> countByCondition();
}
