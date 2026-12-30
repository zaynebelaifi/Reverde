package com.reverde.volunteer.export;

import com.reverde.volunteer.dto.VolunteerDtos.RecoveryProjectRefResponse;
import com.reverde.volunteer.dto.VolunteerDtos.RegistrationResponse;
import com.reverde.volunteer.export.PdfReport.Column;
import com.reverde.volunteer.service.RecoveryProjectRefService;
import com.reverde.volunteer.service.VolunteerDomainService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** PDF of the lists, with the same search and sort as the JSON lists. Project names come from the RabbitMQ read model. */
@Service
public class VolunteerExportService {
    private final VolunteerDomainService service;
    private final RecoveryProjectRefService projects;

    public VolunteerExportService(VolunteerDomainService service, RecoveryProjectRefService projects) {
        this.service = service; this.projects = projects;
    }

    public byte[] volunteers(String search, String availability, String sort) {
        List<List<String>> rows = service.volunteers(search, availability, sort).stream()
            .map(v -> List.of(String.valueOf(v.id()), v.name(), v.email(), label(v.availability()))).toList();
        return PdfReport.table("Volunteers", filters("Search", search, "Availability", availability),
            List.of(new Column("No.", 1), new Column("Name", 4), new Column("Email", 5), new Column("Availability", 2)), rows);
    }

    public byte[] activities(UUID recoveryProjectId, String search, String sort) {
        Map<UUID, String> names = projectNames();
        List<List<String>> rows = service.activities(recoveryProjectId, search, sort).stream()
            .map(a -> List.of(a.date().toString(), a.name(), a.location(), project(a.recoveryProjectId(), names),
                a.enrolledCount() + " / " + a.capacity(), String.valueOf(a.remainingPlaces()))).toList();
        return PdfReport.table("Volunteer activities",
            filters("Search", search, "Project", recoveryProjectId == null ? null : project(recoveryProjectId, names)),
            List.of(new Column("Date", 1.6f), new Column("Activity", 4), new Column("Location", 4),
                new Column("Recovery project", 3), new Column("Enrolled", 1.4f), new Column("Places left", 1.5f)), rows);
    }

    public byte[] registrations(Long volunteerId, Long activityId, Boolean attended, String search, String sort) {
        return registrationTable("Activity registrations",
            filters("Volunteer no.", volunteerId, "Activity no.", activityId, "Attended", attended == null ? null : attended ? "yes" : "no",
                "Search", search),
            service.registrations(volunteerId, activityId, attended, search, sort));
    }

    public byte[] ownRegistrations(String subject) {
        return registrationTable("My enrollments", "", service.registrationsForSubject(subject));
    }

    private byte[] registrationTable(String title, String filters, List<RegistrationResponse> registrations) {
        Map<UUID, String> names = projectNames();
        List<List<String>> rows = registrations.stream()
            .map(r -> List.of(String.valueOf(r.id()), r.volunteerName(), r.activityName(), r.activityDate().toString(),
                project(r.recoveryProjectId(), names), r.attended() ? "Attended" : "Registered")).toList();
        return PdfReport.table(title, filters, List.of(new Column("No.", 1), new Column("Volunteer", 3), new Column("Activity", 4),
            new Column("Date", 1.6f), new Column("Recovery project", 3), new Column("Attendance", 1.7f)), rows);
    }

    private Map<UUID, String> projectNames() {
        return projects.findAll().stream().collect(Collectors.toMap(RecoveryProjectRefResponse::id, RecoveryProjectRefResponse::name));
    }
    private static String project(UUID id, Map<UUID, String> names) {
        return id == null ? "General activity" : names.getOrDefault(id, "Project " + id.toString().substring(0, 8));
    }
    private static String label(String value) { return value.charAt(0) + value.substring(1).toLowerCase(); }
    /** "Search: cork, Attended: yes" from name and value pairs, without the empty ones. */
    private static String filters(Object... pairs) {
        List<String> used = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1] != null && !pairs[i + 1].toString().isBlank()) used.add(pairs[i] + ": " + pairs[i + 1].toString().trim());
        }
        return String.join(", ", used);
    }
}
