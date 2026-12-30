package com.reverde.volunteer.repository;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.reverde.volunteer.domain.Registration;

public interface RegistrationRepository extends JpaRepository<Registration, Long>, JpaSpecificationExecutor<Registration> {
    boolean existsByVolunteer_IdAndActivity_Id(Long volunteerId, Long activityId);
    boolean existsByVolunteer_Id(Long volunteerId);
    boolean existsByActivity_Id(Long activityId);
    long countByActivity_Id(Long activityId);
    /** Loads the volunteer and the activity in the same query. */
    @Override
    @EntityGraph(attributePaths = {"volunteer", "activity"})
    List<Registration> findAll(Specification<Registration> spec, Sort sort);
}
