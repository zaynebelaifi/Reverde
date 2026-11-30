package com.reverde.resource.client;

import com.reverde.resource.config.ResourceProperties;
import com.reverde.resource.exception.DependencyUnavailableException;
import com.reverde.resource.exception.ResourceNotFoundException;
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
 * Implements steps 4-6 of the "allocate equipment" sequence diagram.
 */
@Component
public class RecoveryProjectClient {

    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectClient.class);

    private final RestClient restClient;
    private final ResourceProperties.Recovery settings;

    public RecoveryProjectClient(RestClient.Builder loadBalancedBuilder, ResourceProperties properties) {
        this.settings = properties.recovery();
        this.restClient = loadBalancedBuilder.baseUrl(settings.baseUrl()).build();
    }

    /**
     * Ensures the recovery project exists.
     *
     * @throws ResourceNotFoundException      if recovery-service answers 404
     * @throws DependencyUnavailableException if recovery-service cannot be reached
     */
    public void assertProjectExists(Long recoveryProjectId) {
        if (recoveryProjectId == null) {
            return;
        }
        if (!settings.validationEnabled()) {
            log.debug("Recovery project validation disabled, accepting project {}", recoveryProjectId);
            return;
        }
        try {
            restClient.get()
                    .uri("/api/recovery-projects/{id}", recoveryProjectId)
                    .retrieve()
                    .toBodilessEntity();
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
