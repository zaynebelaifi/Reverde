package com.reverde.volunteer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.reverde.volunteer.domain.Volunteer;

public interface VolunteerRepository extends JpaRepository<Volunteer, Long>, JpaSpecificationExecutor<Volunteer> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    java.util.Optional<Volunteer> findByKeycloakSubject(String keycloakSubject);
    boolean existsByKeycloakSubject(String keycloakSubject);
}
