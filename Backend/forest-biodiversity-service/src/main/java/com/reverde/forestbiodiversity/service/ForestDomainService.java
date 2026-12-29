package com.reverde.forestbiodiversity.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.reverde.forestbiodiversity.domain.BiodiversityObservation;
import com.reverde.forestbiodiversity.domain.ForestSpecies;
import com.reverde.forestbiodiversity.domain.ForestZone;
import com.reverde.forestbiodiversity.domain.Species;
import com.reverde.forestbiodiversity.dto.ForestDtos.*;
import com.reverde.forestbiodiversity.exception.DomainConflictException;
import com.reverde.forestbiodiversity.exception.DomainNotFoundException;
import com.reverde.forestbiodiversity.repository.BiodiversityObservationRepository;
import com.reverde.forestbiodiversity.repository.ForestSpeciesRepository;
import com.reverde.forestbiodiversity.repository.ForestZoneRepository;
import com.reverde.forestbiodiversity.repository.SpeciesRepository;

@Service
@Transactional
public class ForestDomainService {
    private final ForestZoneRepository zones;
    private final SpeciesRepository species;
    private final ForestSpeciesRepository forestSpecies;
    private final BiodiversityObservationRepository observations;
    private final ApplicationEventPublisher events;

    public ForestDomainService(ForestZoneRepository zones, SpeciesRepository species,
            ForestSpeciesRepository forestSpecies, BiodiversityObservationRepository observations,
            ApplicationEventPublisher events) {
        this.zones = zones; this.species = species; this.forestSpecies = forestSpecies;
        this.observations = observations; this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ZoneResponse> zones() { return zones.findAll().stream().map(this::view).toList(); }
    @Transactional(readOnly = true)
    public ZoneResponse zone(Long id) { return view(requireZone(id)); }
    public ZoneResponse createZone(ZoneRequest request) {
        ForestZone saved = zones.save(new ForestZone(clean(request.name()), clean(request.governorate()), request.latitude(), request.longitude()));
        return view(saved);
    }
    public ZoneResponse updateZone(Long id, ZoneRequest request) {
        ForestZone zone = requireZone(id); zone.update(clean(request.name()), clean(request.governorate()), request.latitude(), request.longitude());
        return view(zone);
    }
    public void deleteZone(Long id) {
        ForestZone zone = requireZone(id);
        if (forestSpecies.existsByForestZone_Id(id) || observations.existsByForestZone_Id(id))
            throw new DomainConflictException("Remove the zone's species and observations before deleting it.");
        zones.delete(zone);
    }

    @Transactional(readOnly = true)
    public List<SpeciesResponse> species() { return species.findAll().stream().map(this::view).toList(); }
    @Transactional(readOnly = true)
    public SpeciesResponse species(Long id) { return view(requireSpecies(id)); }
    public SpeciesResponse createSpecies(SpeciesRequest request) {
        if (species.existsByScientificNameIgnoreCase(clean(request.scientificName())))
            throw new DomainConflictException("A species with this scientific name already exists.");
        return view(species.save(new Species(clean(request.commonName()), clean(request.scientificName()), clean(request.type()))));
    }
    public SpeciesResponse updateSpecies(Long id, SpeciesRequest request) {
        Species item = requireSpecies(id);
        if (species.existsByScientificNameIgnoreCaseAndIdNot(clean(request.scientificName()), id))
            throw new DomainConflictException("A species with this scientific name already exists.");
        item.update(clean(request.commonName()), clean(request.scientificName()), clean(request.type()));
        return view(item);
    }
    public void deleteSpecies(Long id) {
        Species item = requireSpecies(id);
        if (forestSpecies.existsBySpecies_Id(id) || observations.existsBySpecies_Id(id))
            throw new DomainConflictException("Remove this species from zones and observations before deleting it.");
        species.delete(item);
    }

    @Transactional(readOnly = true)
    public List<ForestSpeciesResponse> speciesInZone(Long zoneId) {
        requireZone(zoneId);
        return forestSpecies.findByForestZone_IdOrderBySpecies_CommonNameAsc(zoneId).stream().map(this::view).toList();
    }
    public ForestSpeciesResponse addSpeciesToZone(Long zoneId, SpeciesLinkRequest request) {
        ForestZone zone = requireZone(zoneId); Species item = requireSpecies(request.speciesId());
        if (forestSpecies.existsByForestZone_IdAndSpecies_Id(zoneId, item.getId()))
            throw new DomainConflictException("This species is already recorded in the selected zone.");
        return view(forestSpecies.save(new ForestSpecies(zone, item)));
    }
    public void removeSpeciesFromZone(Long zoneId, Long speciesId) {
        requireZone(zoneId); requireSpecies(speciesId);
        if (!forestSpecies.existsByForestZone_IdAndSpecies_Id(zoneId, speciesId))
            throw new DomainNotFoundException("Species is not recorded in this forest zone.");
        if (observations.search(zoneId, speciesId).size() > 0)
            throw new DomainConflictException("A species with observations cannot be removed from this zone.");
        forestSpecies.deleteByForestZone_IdAndSpecies_Id(zoneId, speciesId);
    }

    @Transactional(readOnly = true)
    public List<ObservationResponse> observations(Long zoneId, Long speciesId, String userId, String role) {
        if (zoneId != null) requireZone(zoneId);
        if (speciesId != null) requireSpecies(speciesId);
        boolean reviewer = "OFFICER".equals(role) || "ADMIN".equals(role);
        return observations.search(zoneId, speciesId).stream()
            .filter(item -> reviewer || ("APPROVED".equals(item.getReviewStatus())
                || (userId != null && userId.equals(item.getSubmittedBy()))))
            .map(this::view).toList();
    }
    public ObservationResponse createObservation(ObservationRequest request, String userId) {
        ForestZone zone = requireZone(request.forestZoneId()); Species item = requireSpecies(request.speciesId());
        LocalDateTime observedAt = request.observedAt();
        if (observedAt.isAfter(LocalDateTime.now().plusMinutes(5)))
            throw new IllegalArgumentException("observedAt cannot be in the future.");
        BiodiversityObservation observation = new BiodiversityObservation(zone, item, observedAt, cleanOptional(request.notes()));
        observation.submitter(userId);
        return view(observations.save(observation));
    }
    public ObservationResponse reviewObservation(Long id, String status, String reviewedById) {
        if (!"APPROVED".equals(status) && !"DENIED".equals(status))
            throw new IllegalArgumentException("Review status must be APPROVED or DENIED.");
        BiodiversityObservation observation = observations.findById(id)
            .orElseThrow(() -> new DomainNotFoundException("Observation " + id + " was not found."));
        observation.review(status);
        if ("APPROVED".equals(status)) {
            events.publishEvent(com.reverde.forestbiodiversity.event.BiodiversityObservationApproved
                .of(observation, reviewedById));
        }
        return view(observation);
    }

    private ForestZone requireZone(Long id) { return zones.findById(id).orElseThrow(() -> new DomainNotFoundException("Forest zone " + id + " was not found.")); }
    private Species requireSpecies(Long id) { return species.findById(id).orElseThrow(() -> new DomainNotFoundException("Species " + id + " was not found.")); }
    private ZoneResponse view(ForestZone z) { return new ZoneResponse(z.getId(), z.getName(), z.getGovernorate(), z.getLatitude(), z.getLongitude()); }
    private SpeciesResponse view(Species s) { return new SpeciesResponse(s.getId(), s.getCommonName(), s.getScientificName(), s.getType()); }
    private ForestSpeciesResponse view(ForestSpecies link) {
        Species s = link.getSpecies();
        return new ForestSpeciesResponse(link.getId(), link.getForestZone().getId(), s.getId(), s.getCommonName(), s.getScientificName(), s.getType());
    }
    private ObservationResponse view(BiodiversityObservation observation) {
        Species s = observation.getSpecies(); ForestZone z = observation.getForestZone();
        return new ObservationResponse(observation.getId(), z.getId(), z.getName(), s.getId(), s.getCommonName(),
            s.getScientificName(), observation.getObservedAt(), observation.getNotes(), observation.getSubmittedBy(), observation.getReviewStatus());
    }
    private String clean(String value) { return value.trim(); }
    private String cleanOptional(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
