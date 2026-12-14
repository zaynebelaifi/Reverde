package com.reverde.forestbiodiversity.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.reverde.forestbiodiversity.domain.ForestSpecies;

public interface ForestSpeciesRepository extends JpaRepository<ForestSpecies, Long> {
    List<ForestSpecies> findByForestZone_IdOrderBySpecies_CommonNameAsc(Long zoneId);
    boolean existsByForestZone_IdAndSpecies_Id(Long zoneId, Long speciesId);
    boolean existsByForestZone_Id(Long zoneId);
    boolean existsBySpecies_Id(Long speciesId);
    void deleteByForestZone_IdAndSpecies_Id(Long zoneId, Long speciesId);
}
