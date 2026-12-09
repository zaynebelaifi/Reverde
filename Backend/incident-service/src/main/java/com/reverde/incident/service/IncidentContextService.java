package com.reverde.incident.service;

import com.reverde.incident.dto.IncidentContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentContextService {
    private final FireIncidentService incidents;
    private final ForestZoneLookup forests;

    public IncidentContextService(FireIncidentService incidents, ForestZoneLookup forests) {
        this.incidents = incidents;
        this.forests = forests;
    }

    public IncidentContext get(Long incidentId) {
        var incident = incidents.getIncidentById(incidentId);
        var zone = forests.requireZone(incident.getForestZoneId());
        if (zone.name() == null || zone.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Forest returned a zone without a name.");
        }
        return new IncidentContext(incident.getId(), incident.getStatus(), incident.getForestZoneId(), zone.name(),
            incident.getFireDate(), incident.getLatitude(), incident.getLongitude());
    }
}
