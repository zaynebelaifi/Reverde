package com.reverde.resource.client;

import com.reverde.resource.config.ResourceProperties;
import com.reverde.resource.exception.DependencyUnavailableException;
import com.reverde.resource.exception.ResourceNotFoundException;
import feign.FeignException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Synchronous check of a recovery project, through the OpenFeign client {@link RecoveryServiceApi}.
 * Contract: {@code GET /projects/{projectId}} with a UUID, 200 if the project exists, 404 if not.
 * See documentation/contracts/resource-recovery-contract.md (section 1).
 */
@Component
public class RecoveryProjectClient {

    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectClient.class);

    private final RecoveryServiceApi recoveryService;
    private final ResourceProperties.Recovery settings;

    public RecoveryProjectClient(RecoveryServiceApi recoveryService, ResourceProperties properties) {
        this.recoveryService = recoveryService;
        this.settings = properties.recovery();
    }

    /**
     * Ensures the recovery project exists before equipment is reserved for it.
     *
     * @throws ResourceNotFoundException      if recovery-service answers 404 (allocation answers 404)
     * @throws DependencyUnavailableException if recovery-service cannot be reached (allocation answers 503)
     */
    public void assertProjectExists(UUID recoveryProjectId) {
        if (recoveryProjectId == null) {
            return;
        }
        if (!settings.validationEnabled()) {
            log.debug("Recovery project validation disabled, accepting project {}", recoveryProjectId);
            return;
        }
        try {
            recoveryService.getProject(recoveryProjectId);
            log.info("Recovery project {} confirmed by recovery-service", recoveryProjectId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Recovery project", recoveryProjectId);
        } catch (FeignException.FeignClientException ex) {
            throw new DependencyUnavailableException("recovery-service rejected the lookup: " + ex.status(), ex);
        } catch (FeignException | RestClientException | IllegalStateException ex) {
            // Service down, timeout or 5xx (Feign), or no service token from Keycloak (RestClientException).
            throw new DependencyUnavailableException("recovery-service is unavailable", ex);
        }
    }
}
