package com.reverde.incident.service;

import com.reverde.incident.client.ForestClient;
import com.reverde.incident.client.ForestZoneResponse;
import feign.FeignException;
import feign.codec.DecodeException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ForestZoneLookup {
    private final ForestClient client;

    public ForestZoneLookup(ForestClient client) {
        this.client = client;
    }

    public ForestZoneResponse requireZone(Long zoneId) {
        try {
            ForestZoneResponse zone = client.getZone(zoneId);
            if (zone == null || !zoneId.equals(zone.id())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Forest returned an invalid zone response.");
            }
            return zone;
        } catch (DecodeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Forest returned an unreadable zone response.", ex);
        } catch (FeignException ex) {
            if (ex.status() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Forest zone " + zoneId + " was not found.", ex);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Forest service is unavailable; no incident changes were saved.", ex);
        }
    }

    public java.util.List<ForestZoneResponse> listZones() {
        try {
            java.util.List<ForestZoneResponse> zones = client.getZones();
            if (zones == null || zones.stream().anyMatch(zone -> zone == null || zone.id() == null
                || zone.id() <= 0 || zone.name() == null || zone.name().isBlank())
                || zones.stream().map(ForestZoneResponse::id).distinct().count() != zones.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Forest returned an invalid zone list.");
            }
            return zones.stream().sorted(java.util.Comparator.comparing(ForestZoneResponse::name,
                String.CASE_INSENSITIVE_ORDER).thenComparing(ForestZoneResponse::id)).toList();
        } catch (DecodeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Forest returned an unreadable zone list.", ex);
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Forest zones are unavailable. Start Biodiversity or try again later.", ex);
        }
    }
}
