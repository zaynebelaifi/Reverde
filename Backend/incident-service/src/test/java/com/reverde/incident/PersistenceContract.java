package com.reverde.incident;

import java.time.LocalDate;
import com.reverde.incident.entity.DamageAssessment;
import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.repository.DamageAssessmentRepository;
import com.reverde.incident.repository.FireIncidentRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
abstract class PersistenceContract {
    @Autowired FireIncidentRepository incidents;
    @Autowired DamageAssessmentRepository assessments;
    @Autowired EntityManager entityManager;

    @BeforeEach void requireRollbackTransaction() {
        assertThat(TestTransaction.isActive()).as("Persistence checks must run inside a rollback transaction").isTrue();
    }

    @Test void savesAndReloadsBothEntitiesWithGeneratedIdsAndStringStatus() {
        FireIncident incident = incidents.saveAndFlush(new FireIncident(1L, LocalDate.of(2026, 11, 30), 36.8, 10.2));
        DamageAssessment damage = assessments.saveAndFlush(new DamageAssessment(incident.getId(), 12.5, "HIGH", "Integration test"));
        assertThat(incident.getId()).isPositive();
        assertThat(damage.getId()).isPositive();
        entityManager.clear();

        FireIncident storedIncident = incidents.findById(incident.getId()).orElseThrow();
        DamageAssessment storedDamage = assessments.findById(damage.getId()).orElseThrow();
        assertThat(storedIncident.getStatus()).isEqualTo(IncidentStatus.REPORTED);
        assertThat(storedDamage.getIncidentId()).isEqualTo(storedIncident.getId());
        assertThat(storedDamage.getBurnedAreaHa()).isEqualTo(12.5);
        assertThat(storedDamage.getNotes()).isEqualTo("Integration test");
        assertThat(entityManager.createNativeQuery("SELECT status FROM fire_incidents WHERE id = :id")
            .setParameter("id", incident.getId()).getSingleResult()).isEqualTo("REPORTED");
    }

    @Test void rejectsAnAssessmentWithoutAnExistingIncident() {
        assertThatThrownBy(() -> assessments.saveAndFlush(new DamageAssessment(Long.MAX_VALUE, 1.0, "LOW", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsNegativeBurnedArea() {
        FireIncident incident = incidents.saveAndFlush(new FireIncident(1L, LocalDate.of(2026, 11, 30), 36.8, 10.2));
        assertThatThrownBy(() -> assessments.saveAndFlush(new DamageAssessment(incident.getId(), -1.0, "LOW", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
