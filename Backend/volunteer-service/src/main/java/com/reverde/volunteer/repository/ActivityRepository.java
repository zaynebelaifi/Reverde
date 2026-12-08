package com.reverde.volunteer.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.volunteer.domain.Activity;

public interface ActivityRepository extends JpaRepository<Activity, Long> {
    List<Activity> findAllByOrderByDateAscNameAsc();
    List<Activity> findByRecoveryProjectIdOrderByDateAsc(UUID recoveryProjectId);
}
