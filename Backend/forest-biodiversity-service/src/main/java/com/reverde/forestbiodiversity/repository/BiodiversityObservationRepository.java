package com.reverde.forestbiodiversity.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.reverde.forestbiodiversity.domain.BiodiversityObservation;

public interface BiodiversityObservationRepository extends JpaRepository<BiodiversityObservation, Long> {
    @Query("select o from BiodiversityObservation o where (:zoneId is null or o.forestZone.id = :zoneId) "
        + "and (:speciesId is null or o.species.id = :speciesId) order by o.observedAt desc")
    List<BiodiversityObservation> search(@Param("zoneId") Long zoneId, @Param("speciesId") Long speciesId);
    boolean existsByForestZone_Id(Long zoneId);
    boolean existsBySpecies_Id(Long speciesId);
}
