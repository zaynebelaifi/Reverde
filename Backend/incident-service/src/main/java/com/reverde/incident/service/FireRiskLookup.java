package com.reverde.incident.service;

import com.reverde.incident.client.FireRiskClient;
import com.reverde.incident.client.LatestRiskResponse;
import com.reverde.incident.dto.FireRiskContext;
import com.reverde.incident.dto.FireRiskContext.Status;
import feign.FeignException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class FireRiskLookup {
    private static final Logger log = LoggerFactory.getLogger(FireRiskLookup.class);
    static final Duration CACHE_FOR = Duration.ofMinutes(3);
    static final Duration STALE_AFTER = Duration.ofDays(3);
    private static final Set<String> LEVELS = Set.of("LOW", "MODERATE", "HIGH", "VERY_HIGH");

    private record Cached(Instant at, LatestRiskResponse risk, Status failure) {}

    private final FireRiskClient client;
    private final Clock clock;
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    @Autowired
    public FireRiskLookup(FireRiskClient client) {
        this(client, Clock.systemUTC());
    }

    FireRiskLookup(FireRiskClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    public FireRiskContext forZone(Long zoneId, LocalDate fireDate) {
        Cached answer = fetch(zoneId);
        if (answer.failure() == Status.NO_ASSESSMENT) {
            return new FireRiskContext(zoneId, Status.NO_ASSESSMENT, null, null, null, null,
                    "No fire-risk assessment for this zone yet.");
        }
        if (answer.failure() != null) {
            return new FireRiskContext(zoneId, Status.UNAVAILABLE, null, null, null, null,
                    "Fire risk is unavailable right now.");
        }
        LatestRiskResponse risk = answer.risk();
        Instant reference = (fireDate == null ? LocalDate.now(clock) : fireDate).atStartOfDay(ZoneOffset.UTC).toInstant();
        boolean stale = risk.assessedAt().isBefore(reference.minus(STALE_AFTER));
        return new FireRiskContext(zoneId, stale ? Status.STALE : Status.AVAILABLE, risk.riskLevel(), risk.riskScore(),
                risk.assessedAt(), risk.id(),
                stale ? "Old assessment: it may not reflect the conditions of this fire." : null);
    }

    private Cached fetch(Long zoneId) {
        Instant now = clock.instant();
        Cached cached = cache.get(zoneId);
        if (cached != null && cached.at().plus(CACHE_FOR).isAfter(now)) return cached;
        Cached fresh;
        try {
            LatestRiskResponse risk = client.latest(zoneId);
            fresh = valid(risk, zoneId) ? new Cached(now, risk, null) : new Cached(now, null, Status.UNAVAILABLE);
            if (fresh.failure() != null) log.warn("Fire Risk returned an invalid assessment for zone {}", zoneId);
        } catch (FeignException exception) {
            fresh = new Cached(now, null, exception.status() == 404 ? Status.NO_ASSESSMENT : Status.UNAVAILABLE);
            if (exception.status() != 404) log.info("Fire Risk unavailable for zone {}: {}", zoneId, exception.getMessage());
        } catch (RuntimeException exception) {
            fresh = new Cached(now, null, Status.UNAVAILABLE);
            log.info("Fire Risk unavailable for zone {}: {}", zoneId, exception.getMessage());
        }
        if (fresh.failure() == Status.UNAVAILABLE) fresh = new Cached(now.minus(CACHE_FOR).plusSeconds(20), null, Status.UNAVAILABLE);
        cache.put(zoneId, fresh);
        return fresh;
    }

    private static boolean valid(LatestRiskResponse risk, Long zoneId) {
        return risk != null && zoneId.equals(risk.forestZoneId()) && risk.assessedAt() != null
                && risk.riskScore() != null && risk.riskScore() >= 0 && risk.riskScore() <= 100
                && risk.riskLevel() != null && LEVELS.contains(risk.riskLevel());
    }
}
