package com.reverde.resource.client;

import com.reverde.resource.config.ResourceProperties;
import com.reverde.resource.exception.DependencyUnavailableException;
import com.reverde.resource.exception.ResourceNotFoundException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Synchronous REST call to recovery-service, located through Eureka
 * ({@code http://recovery-service} is resolved by the Spring Cloud load balancer).
 * Contract: {@code GET /projects/{projectId}} with a UUID, 200 if the project exists, 404 if not.
 * See documentation/contracts/resource-recovery-contract.md (section 1).
 */
@Component
public class RecoveryProjectClient {

    static final String PROJECT_PATH = "/projects/{projectId}";
    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectClient.class);

    private final RestClient restClient;
    private final ResourceProperties.Recovery settings;

    public RecoveryProjectClient(ServiceTokenProvider tokens, RestClient.Builder loadBalancedBuilder, ResourceProperties properties) {
        this.settings = properties.recovery();
        this.restClient = loadBalancedBuilder.baseUrl(settings.baseUrl()).requestInterceptor((request, body, execution) -> {
            request.getHeaders().setBearerAuth(tokens.token());
            return execution.execute(request, body);
        }).build();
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
            restClient.get()
                    .uri(PROJECT_PATH, recoveryProjectId)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Recovery project {} confirmed by recovery-service", recoveryProjectId);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ResourceNotFoundException("Recovery project", recoveryProjectId);
            }
            throw new DependencyUnavailableException("recovery-service rejected the lookup: " + ex.getStatusCode(), ex);
        } catch (RestClientException | IllegalStateException ex) {
            throw new DependencyUnavailableException("recovery-service is unavailable", ex);
        }
    }
}
