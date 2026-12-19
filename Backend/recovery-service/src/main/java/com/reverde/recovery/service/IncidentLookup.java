package com.reverde.recovery.service;

import com.reverde.recovery.client.DamageAssessmentResponse;
import com.reverde.recovery.client.IncidentClient;
import com.reverde.recovery.client.IncidentSummary;
import feign.FeignException;
import feign.codec.DecodeException;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClientException;

@Service
public class IncidentLookup {
    private final IncidentClient client;

    public IncidentLookup(IncidentClient client) { this.client = client; }

    public IncidentSummary requireVerified(Long incidentId, Long zoneId) {
        IncidentSummary incident = call(() -> client.getIncident(incidentId));
        if (incident == null || !incidentId.equals(incident.id()) || incident.forestZoneId() == null
            || incident.forestZoneId() <= 0 || incident.status() == null
            || !Set.of("REPORTED", "VERIFIED", "CLOSED").contains(incident.status())) {
            throw invalidResponse();
        }
        if (!"VERIFIED".equals(incident.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Recovery projects require a VERIFIED incident.");
        }
        if (!zoneId.equals(incident.forestZoneId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "forestZoneId does not match the incident's forest zone.");
        }
        return incident;
    }

    public List<DamageAssessmentResponse> damageAssessments(Long incidentId) {
        List<DamageAssessmentResponse> result = call(() -> client.getDamageAssessments(incidentId));
        if (result == null || result.stream().anyMatch(item -> item == null || item.id() == null
            || item.id() <= 0 || !incidentId.equals(item.incidentId()) || item.burnedAreaHa() == null
            || !Double.isFinite(item.burnedAreaHa()) || item.burnedAreaHa() < 0
            || item.severity() == null || item.severity().isBlank())) throw invalidResponse();
        return result;
    }

    public com.reverde.recovery.client.IncidentContext context(Long incidentId, Long zoneId) {
        var result = call(() -> client.getContext(incidentId));
        if (result == null || !incidentId.equals(result.id()) || result.forestZoneId() == null
            || result.forestZoneId() <= 0 || result.forestZoneName() == null || result.forestZoneName().isBlank()
            || result.status() == null || !Set.of("REPORTED", "VERIFIED", "CLOSED").contains(result.status())
            || result.fireDate() == null || result.latitude() == null || result.longitude() == null
            || !Double.isFinite(result.latitude()) || !Double.isFinite(result.longitude())
            || Math.abs(result.latitude()) > 90 || Math.abs(result.longitude()) > 180) throw invalidResponse();
        if (!zoneId.equals(result.forestZoneId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The incident's forest zone has changed since this project was created.");
        }
        return result;
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (DecodeException ex) {
            throw invalidResponse();
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Incident service authentication is unavailable.", ex);
        } catch (FeignException ex) {
            if (ex.status() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident or its forest zone was not found.");
            }
            if (ex.status() == 502) throw invalidResponse();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Incident service is unavailable; no recovery changes were saved.");
        }
    }

    private static ResponseStatusException invalidResponse() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Incident service returned an invalid response.");
    }
}
