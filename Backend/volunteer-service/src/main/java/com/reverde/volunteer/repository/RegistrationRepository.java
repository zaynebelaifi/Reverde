package com.reverde.volunteer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.reverde.volunteer.domain.Registration;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    boolean existsByVolunteer_IdAndActivity_Id(Long volunteerId, Long activityId);
    boolean existsByVolunteer_Id(Long volunteerId);
    boolean existsByActivity_Id(Long activityId);
    long countByActivity_Id(Long activityId);
    @Query("select r from Registration r where (:volunteerId is null or r.volunteer.id = :volunteerId) "
        + "and (:activityId is null or r.activity.id = :activityId) order by r.id desc")
    List<Registration> search(@Param("volunteerId") Long volunteerId, @Param("activityId") Long activityId);
}
