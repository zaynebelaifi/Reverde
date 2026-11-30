package com.reverde.forestbiodiversity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.forestbiodiversity.domain.Species;

public interface SpeciesRepository extends JpaRepository<Species, Long> {
    boolean existsByScientificNameIgnoreCase(String scientificName);
    boolean existsByScientificNameIgnoreCaseAndIdNot(String scientificName, Long id);
}
