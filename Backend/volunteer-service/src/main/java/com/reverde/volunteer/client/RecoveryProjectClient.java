package com.reverde.volunteer.client;

import com.reverde.volunteer.exception.DependencyUnavailableException;
import com.reverde.volunteer.exception.DomainNotFoundException;
import feign.FeignException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Synchronous check of a recovery project, through the OpenFeign client {@link RecoveryServiceApi}.
 * Contract: {@code GET /projects/{projectId}} with a UUID, 200 if the project exists, 404 if not.
 * See documentation/contracts/volunteer-recovery-contract.md.
 */
@Component
public class RecoveryProjectClient {
    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectClient.class);
    private final RecoveryServiceApi recoveryService;
    private final boolean validationEnabled;

    public RecoveryProjectClient(RecoveryServiceApi recoveryService,
                                 @Value("${reverde.recovery.validation-enabled:true}") boolean validationEnabled) {
        this.recoveryService = recoveryService;
        this.validationEnabled = validationEnabled;
    }

    /**
     * Ensures the recovery project exists before an activity is linked to it.
     *
     * @throws DomainNotFoundException        if recovery-service answers 404 (the activity request answers 404)
     * @throws DependencyUnavailableException if recovery-service cannot be reached (the request answers 503)
     */
    public void assertProjectExists(UUID recoveryProjectId) {
        if (recoveryProjectId == null) return;
        if (!validationEnabled) {
            log.debug("Recovery project validation disabled, accepting project {}", recoveryProjectId);
            return;
        }
        try {
            recoveryService.getProject(recoveryProjectId);
            log.info("Recovery project {} confirmed by recovery-service", recoveryProjectId);
        } catch (FeignException.NotFound ex) {
            throw new DomainNotFoundException("Recovery project " + recoveryProjectId + " was not found.");
        } catch (FeignException.FeignClientException ex) {
            throw new DependencyUnavailableException("recovery-service rejected the lookup: " + ex.status(), ex);
        } catch (FeignException | RestClientException | IllegalStateException ex) {
            // Service down, timeout or 5xx (Feign), or no service token from Keycloak (RestClientException).
            throw new DependencyUnavailableException("recovery-service is unavailable", ex);
        }
    }
}
