package com.reverde.volunteer.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.reverde.volunteer.client.KeycloakAdminClient;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.reverde.volunteer.client.RecoveryProjectClient;
import com.reverde.volunteer.domain.Activity;
import com.reverde.volunteer.domain.Registration;
import com.reverde.volunteer.domain.Volunteer;
import com.reverde.volunteer.dto.VolunteerDtos.*;
import com.reverde.volunteer.event.VolunteerEvents.VolunteerRegistered;
import com.reverde.volunteer.exception.DomainConflictException;
import com.reverde.volunteer.exception.DomainNotFoundException;
import com.reverde.volunteer.repository.ActivityRepository;
import com.reverde.volunteer.repository.RegistrationRepository;
import com.reverde.volunteer.repository.VolunteerRepository;

@Service
@Transactional
public class VolunteerDomainService {
    private static final Map<String, String> VOLUNTEER_SORT = Map.of("id", "id", "name", "name", "email", "email", "availability", "availability");
    private static final Map<String, String> ACTIVITY_SORT = Map.of("id", "id", "name", "name", "date", "date", "location", "location", "capacity", "capacity");
    private static final Map<String, String> REGISTRATION_SORT = Map.of("id", "id", "volunteerName", "volunteer.name",
        "activityName", "activity.name", "activityDate", "activity.date", "attended", "attended");
    private static final List<String> AVAILABILITIES = List.of("AVAILABLE", "LIMITED", "UNAVAILABLE");
    private final VolunteerRepository volunteers;
    private final ActivityRepository activities;
    private final RegistrationRepository registrations;
    private final RecoveryProjectClient recoveryProjects;
    private final ApplicationEventPublisher events;
    private final KeycloakAdminClient keycloak;

    public VolunteerDomainService(VolunteerRepository volunteers, ActivityRepository activities, RegistrationRepository registrations,
                                  RecoveryProjectClient recoveryProjects, ApplicationEventPublisher events, KeycloakAdminClient keycloak) {
        this.volunteers = volunteers; this.activities = activities; this.registrations = registrations;
        this.recoveryProjects = recoveryProjects; this.events = events; this.keycloak = keycloak;
    }

    @Transactional(readOnly = true)
    public List<VolunteerResponse> volunteers(String search, String availability, String sort) {
        Specification<Volunteer> spec = Specification.where(null);
        String text = ListQuery.pattern(search);
        if (text != null) spec = spec.and((root, q, cb) -> cb.or(cb.like(cb.lower(root.get("name")), text, ListQuery.ESCAPE),
            cb.like(cb.lower(root.get("email")), text, ListQuery.ESCAPE)));
        if (availability != null && !availability.isBlank()) {
            if (!AVAILABILITIES.contains(availability)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "availability must be AVAILABLE, LIMITED, or UNAVAILABLE.");
            }
            spec = spec.and((root, q, cb) -> cb.equal(root.get("availability"), availability));
        }
        return volunteers.findAll(spec, ListQuery.sort(sort, VOLUNTEER_SORT, Sort.by("id"))).stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public VolunteerResponse volunteer(Long id) { return view(requireVolunteer(id)); }
    public VolunteerResponse createVolunteer(VolunteerRequest request) {
        String email = clean(request.email()).toLowerCase();
        if (volunteers.existsByEmailIgnoreCase(email)) throw new DomainConflictException("A volunteer with this email already exists.");
        return view(volunteers.save(new Volunteer(clean(request.name()), email, request.availability())));
    }
    /** Creates the profile and grants VOLUNTEER to the signed-in Keycloak subject. Safe to retry after a failed response. */
    public VolunteerResponse joinVolunteer(String subject, String name, String email, String availability) {
        if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw new DomainConflictException("Your Keycloak account must include a user id and email address.");
        }
        Volunteer volunteer = volunteers.findByKeycloakSubject(subject).orElse(null);
        if (volunteer == null) {
            String normalizedEmail = clean(email).toLowerCase();
            if (volunteers.existsByEmailIgnoreCase(normalizedEmail)) {
                throw new DomainConflictException("A volunteer profile already uses this email. Ask an officer to link it to your account.");
            }
            volunteer = new Volunteer(clean(name == null || name.isBlank() ? email : name), normalizedEmail,
                availability == null || availability.isBlank() ? "AVAILABLE" : availability, subject);
        }
        keycloak.grantVolunteerRole(subject);
        return view(volunteers.save(volunteer));
    }
    @Transactional(readOnly = true)
    public VolunteerResponse volunteerForSubject(String subject) {
        return volunteers.findByKeycloakSubject(subject).map(this::view)
            .orElseThrow(() -> new DomainNotFoundException("Your volunteer profile was not found. Complete volunteer registration first."));
    }
    public VolunteerResponse updateVolunteer(Long id, VolunteerRequest request) {
        Volunteer volunteer = requireVolunteer(id); String email = clean(request.email()).toLowerCase();
        if (volunteers.existsByEmailIgnoreCaseAndIdNot(email, id)) throw new DomainConflictException("A volunteer with this email already exists.");
        volunteer.update(clean(request.name()), email, request.availability()); return view(volunteer);
    }
    public void deleteVolunteer(Long id) {
        Volunteer volunteer = requireVolunteer(id);
        if (registrations.existsByVolunteer_Id(id)) throw new DomainConflictException("Delete this volunteer's registrations before deleting the profile.");
        volunteers.delete(volunteer);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> activities(UUID recoveryProjectId, String search, String sort) {
        Specification<Activity> spec = Specification.where(null);
        String text = ListQuery.pattern(search);
        if (text != null) spec = spec.and((root, q, cb) -> cb.or(cb.like(cb.lower(root.get("name")), text, ListQuery.ESCAPE),
            cb.like(cb.lower(root.get("location")), text, ListQuery.ESCAPE)));
        if (recoveryProjectId != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("recoveryProjectId"), recoveryProjectId));
        return activities.findAll(spec, ListQuery.sort(sort, ACTIVITY_SORT, Sort.by("date", "name"))).stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public ActivityResponse activity(Long id) { return view(requireActivity(id)); }
    /** Synchronous check with recovery-service first: nothing is saved for an unknown project (404) or when it is down (503). */
    public ActivityResponse createActivity(ActivityRequest request) {
        recoveryProjects.assertProjectExists(request.recoveryProjectId());
        return view(activities.save(new Activity(request.recoveryProjectId(), clean(request.name()), request.date(),
            location(request.location(), null), capacity(request.capacity(), 20))));
    }
    public ActivityResponse updateActivity(Long id, ActivityRequest request) {
        Activity activity = lockActivity(id);
        long enrolled = registrations.countByActivity_Id(id);
        int newCapacity = capacity(request.capacity(), activity.getCapacity());
        if (newCapacity < enrolled) throw new DomainConflictException("Capacity cannot be lower than the " + enrolled + " current enrollment(s).");
        recoveryProjects.assertProjectExists(request.recoveryProjectId());
        activity.update(request.recoveryProjectId(), clean(request.name()), request.date(), location(request.location(), activity.getLocation()), newCapacity);
        return view(activity);
    }
    public void deleteActivity(Long id) {
        Activity activity = lockActivity(id);
        if (registrations.existsByActivity_Id(id)) throw new DomainConflictException("Delete the activity's registrations before deleting it.");
        activities.delete(activity);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> registrations(Long volunteerId, Long activityId, Boolean attended, String search, String sort) {
        if (volunteerId != null) requireVolunteer(volunteerId);
        if (activityId != null) requireActivity(activityId);
        Specification<Registration> spec = Specification.where(null);
        String text = ListQuery.pattern(search);
        if (text != null) spec = spec.and((root, q, cb) -> cb.or(cb.like(cb.lower(root.get("volunteer").get("name")), text, ListQuery.ESCAPE),
            cb.like(cb.lower(root.get("activity").get("name")), text, ListQuery.ESCAPE)));
        if (volunteerId != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("volunteer").get("id"), volunteerId));
        if (activityId != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("activity").get("id"), activityId));
        if (attended != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("attended"), attended));
        return registrations.findAll(spec, ListQuery.sort(sort, REGISTRATION_SORT, Sort.by(Sort.Direction.DESC, "id"))).stream()
            .map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public List<RegistrationResponse> registrationsForSubject(String subject) {
        Volunteer volunteer = volunteers.findByKeycloakSubject(subject)
            .orElseThrow(() -> new DomainNotFoundException("Your volunteer profile was not found."));
        return registrations(volunteer.getId(), null, null, null, null);
    }
    @Transactional(readOnly = true)
    public RegistrationResponse registration(Long id) { return view(requireRegistration(id)); }
    @Transactional(readOnly = true)
    public RegistrationResponse ownRegistration(String subject, Long id) { return view(requireOwnRegistration(subject, id)); }
    public RegistrationResponse register(RegistrationRequest request) {
        Volunteer volunteer = requireVolunteer(request.volunteerId());
        Activity activity = activities.findByIdForUpdate(request.activityId()).orElseThrow(() -> new DomainNotFoundException("Activity " + request.activityId() + " was not found."));
        if (registrations.existsByVolunteer_IdAndActivity_Id(volunteer.getId(), activity.getId()))
            throw new DomainConflictException("This volunteer is already registered for this activity.");
        long enrolled = registrations.countByActivity_Id(activity.getId());
        if (enrolled >= activity.getCapacity()) throw new DomainConflictException("This activity is full. No places remain.");
        Registration saved = registrations.save(new Registration(volunteer, activity));
        // Announced to recovery-service after commit, only when the activity belongs to a recovery project.
        if (activity.getRecoveryProjectId() != null) {
            events.publishEvent(VolunteerRegistered.of(saved.getId(), volunteer.getId(), activity.getId(), activity.getRecoveryProjectId()));
        }
        return view(saved);
    }
    public RegistrationResponse enroll(String subject, Long activityId) {
        Volunteer volunteer = volunteers.findByKeycloakSubject(subject)
            .orElseThrow(() -> new DomainNotFoundException("Your volunteer profile was not found. Complete volunteer registration first."));
        return register(new RegistrationRequest(volunteer.getId(), activityId));
    }
    public void cancelOwnRegistration(String subject, Long registrationId) {
        registrations.delete(requireOwnRegistration(subject, registrationId));
    }
    public RegistrationResponse updateRegistration(Long id, RegistrationUpdate request) {
        Registration registration = requireRegistration(id); registration.setAttended(request.attended()); return view(registration);
    }
    public void deleteRegistration(Long id) { registrations.delete(requireRegistration(id)); }

    private Volunteer requireVolunteer(Long id) { return volunteers.findById(id).orElseThrow(() -> new DomainNotFoundException("Volunteer " + id + " was not found.")); }
    private Activity requireActivity(Long id) { return activities.findById(id).orElseThrow(() -> new DomainNotFoundException("Activity " + id + " was not found.")); }
    private Activity lockActivity(Long id) { return activities.findByIdForUpdate(id).orElseThrow(() -> new DomainNotFoundException("Activity " + id + " was not found.")); }
    private Registration requireRegistration(Long id) { return registrations.findById(id).orElseThrow(() -> new DomainNotFoundException("Registration " + id + " was not found.")); }
    /** Someone else's registration answers 404 too, so its existence is not revealed. */
    private Registration requireOwnRegistration(String subject, Long id) {
        return registrations.findById(id).filter(r -> subject.equals(r.getVolunteer().getKeycloakSubject()))
            .orElseThrow(() -> new DomainNotFoundException("Your registration was not found."));
    }
    private VolunteerResponse view(Volunteer v) { return new VolunteerResponse(v.getId(), v.getName(), v.getEmail(), v.getAvailability()); }
    private ActivityResponse view(Activity a) {
        long enrolled = registrations.countByActivity_Id(a.getId());
        return new ActivityResponse(a.getId(), a.getRecoveryProjectId(), a.getName(), a.getDate(), a.getLocation(),
            a.getCapacity(), enrolled, Math.max(0, a.getCapacity() - enrolled));
    }
    private RegistrationResponse view(Registration r) {
        Volunteer v = r.getVolunteer(); Activity a = r.getActivity();
        return new RegistrationResponse(r.getId(), v.getId(), v.getName(), a.getId(), a.getName(), a.getRecoveryProjectId(), a.getDate(), r.isAttended());
    }
    private String clean(String value) { return value.trim(); }
    private String location(String value, String fallback) { return value == null || value.isBlank() ? (fallback == null ? "Location to be confirmed" : fallback) : clean(value); }
    private int capacity(Integer value, int fallback) { return value == null || value == 0 ? fallback : value; }
}
