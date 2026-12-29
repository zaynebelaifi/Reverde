package com.reverde.forestbiodiversity.service;

import com.reverde.forestbiodiversity.client.IncidentClient;
import com.reverde.forestbiodiversity.client.IncidentSummary;
import feign.FeignException;
import feign.codec.DecodeException;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ForestIncidentService {
    private static final Set<String> STATUSES = Set.of("REPORTED", "VERIFIED", "CLOSED");
    private final ForestDomainService forests;
    private final IncidentClient incidents;

    public ForestIncidentService(ForestDomainService forests, IncidentClient incidents) {
        this.forests = forests;
        this.incidents = incidents;
    }

    public List<IncidentSummary> list(Long zoneId, String status) {
        forests.zone(zoneId);
        if (status != null && !STATUSES.contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status must be REPORTED, VERIFIED or CLOSED.");
        }
        List<IncidentSummary> result = call(() -> incidents.getIncidents(zoneId, status));
        if (result == null || result.stream().anyMatch(item -> !valid(item)
                || !zoneId.equals(item.forestZoneId()) || (status != null && !status.equals(item.status())))) {
            throw invalidResponse();
        }
        return result;
    }

    public IncidentSummary get(Long zoneId, Long incidentId) {
        forests.zone(zoneId);
        if (incidentId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "incidentId must be positive.");
        }
        IncidentSummary result = call(() -> incidents.getIncident(incidentId));
        if (!valid(result) || !incidentId.equals(result.id())) throw invalidResponse();
        if (!zoneId.equals(result.forestZoneId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident does not belong to this forest zone.");
        }
        return result;
    }

    private static boolean valid(IncidentSummary item) {
        return item != null && item.id() != null && item.id() > 0 && item.forestZoneId() != null
            && item.forestZoneId() > 0 && item.status() != null && STATUSES.contains(item.status());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (DecodeException ex) {
            throw invalidResponse();
        } catch (FeignException ex) {
            if (ex.status() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident was not found.");
            }
            if (ex.status() == 401 || ex.status() == 403) {
                throw new ResponseStatusException(HttpStatus.valueOf(ex.status()), "Sign in as an officer to see the incidents.");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Incident service is unavailable. Try again later.");
        }
    }

    private static ResponseStatusException invalidResponse() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Incident service returned an invalid response.");
    }
}
