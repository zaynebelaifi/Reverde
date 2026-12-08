package com.reverde.volunteer.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
    private final VolunteerRepository volunteers;
    private final ActivityRepository activities;
    private final RegistrationRepository registrations;
    private final RecoveryProjectClient recoveryProjects;
    private final ApplicationEventPublisher events;

    public VolunteerDomainService(VolunteerRepository volunteers, ActivityRepository activities, RegistrationRepository registrations,
                                  RecoveryProjectClient recoveryProjects, ApplicationEventPublisher events) {
        this.volunteers = volunteers; this.activities = activities; this.registrations = registrations;
        this.recoveryProjects = recoveryProjects; this.events = events;
    }

    @Transactional(readOnly = true)
    public List<VolunteerResponse> volunteers() { return volunteers.findAll().stream().map(this::view).toList(); }
    @Transactional(readOnly = true)
    public VolunteerResponse volunteer(Long id) { return view(requireVolunteer(id)); }
    public VolunteerResponse createVolunteer(VolunteerRequest request) {
        String email = clean(request.email()).toLowerCase();
        if (volunteers.existsByEmailIgnoreCase(email)) throw new DomainConflictException("A volunteer with this email already exists.");
        return view(volunteers.save(new Volunteer(clean(request.name()), email, request.availability())));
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
    public List<ActivityResponse> activities(UUID recoveryProjectId) {
        List<Activity> result = recoveryProjectId == null ? activities.findAllByOrderByDateAscNameAsc()
            : activities.findByRecoveryProjectIdOrderByDateAsc(recoveryProjectId);
        return result.stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public ActivityResponse activity(Long id) { return view(requireActivity(id)); }
    /** Synchronous check with recovery-service first: nothing is saved for an unknown project (404) or when it is down (503). */
    public ActivityResponse createActivity(ActivityRequest request) {
        recoveryProjects.assertProjectExists(request.recoveryProjectId());
        return view(activities.save(new Activity(request.recoveryProjectId(), clean(request.name()), request.date())));
    }
    public ActivityResponse updateActivity(Long id, ActivityRequest request) {
        Activity activity = requireActivity(id);
        recoveryProjects.assertProjectExists(request.recoveryProjectId());
        activity.update(request.recoveryProjectId(), clean(request.name()), request.date());
        return view(activity);
    }
    public void deleteActivity(Long id) {
        Activity activity = requireActivity(id);
        if (registrations.existsByActivity_Id(id)) throw new DomainConflictException("Delete the activity's registrations before deleting it.");
        activities.delete(activity);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> registrations(Long volunteerId, Long activityId) {
        if (volunteerId != null) requireVolunteer(volunteerId);
        if (activityId != null) requireActivity(activityId);
        return registrations.search(volunteerId, activityId).stream().map(this::view).toList();
    }
    public RegistrationResponse register(RegistrationRequest request) {
        Volunteer volunteer = requireVolunteer(request.volunteerId()); Activity activity = requireActivity(request.activityId());
        if (registrations.existsByVolunteer_IdAndActivity_Id(volunteer.getId(), activity.getId()))
            throw new DomainConflictException("This volunteer is already registered for this activity.");
        Registration saved = registrations.save(new Registration(volunteer, activity));
        // Announced to recovery-service after commit, only when the activity belongs to a recovery project.
        if (activity.getRecoveryProjectId() != null) {
            events.publishEvent(VolunteerRegistered.of(saved.getId(), volunteer.getId(), activity.getId(), activity.getRecoveryProjectId()));
        }
        return view(saved);
    }
    public RegistrationResponse updateRegistration(Long id, RegistrationUpdate request) {
        Registration registration = requireRegistration(id); registration.setAttended(request.attended()); return view(registration);
    }
    public void deleteRegistration(Long id) { registrations.delete(requireRegistration(id)); }

    private Volunteer requireVolunteer(Long id) { return volunteers.findById(id).orElseThrow(() -> new DomainNotFoundException("Volunteer " + id + " was not found.")); }
    private Activity requireActivity(Long id) { return activities.findById(id).orElseThrow(() -> new DomainNotFoundException("Activity " + id + " was not found.")); }
    private Registration requireRegistration(Long id) { return registrations.findById(id).orElseThrow(() -> new DomainNotFoundException("Registration " + id + " was not found.")); }
    private VolunteerResponse view(Volunteer v) { return new VolunteerResponse(v.getId(), v.getName(), v.getEmail(), v.getAvailability()); }
    private ActivityResponse view(Activity a) { return new ActivityResponse(a.getId(), a.getRecoveryProjectId(), a.getName(), a.getDate()); }
    private RegistrationResponse view(Registration r) {
        Volunteer v = r.getVolunteer(); Activity a = r.getActivity();
        return new RegistrationResponse(r.getId(), v.getId(), v.getName(), a.getId(), a.getName(), a.getRecoveryProjectId(), a.getDate(), r.isAttended());
    }
    private String clean(String value) { return value.trim(); }
}
