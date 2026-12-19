package com.reverde.volunteer.client;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.reverde.volunteer.exception.DependencyUnavailableException;
import com.reverde.volunteer.exception.DomainNotFoundException;

/**
 * Synchronous REST call to recovery-service, located through Eureka
 * ({@code http://recovery-service} is resolved by the Spring Cloud load balancer).
 * Contract: {@code GET /projects/{projectId}} with a UUID, 200 if the project exists, 404 if not.
 * See documentation/contracts/volunteer-recovery-contract.md.
 */
@Component
public class RecoveryProjectClient {
    static final String PROJECT_PATH = "/projects/{projectId}";
    private static final Logger log = LoggerFactory.getLogger(RecoveryProjectClient.class);

    private final RestClient restClient;
    private final boolean validationEnabled;

    public RecoveryProjectClient(ServiceTokenProvider tokens, RestClient.Builder loadBalancedBuilder,
                                 @Value("${reverde.recovery.base-url:http://recovery-service}") String baseUrl,
                                 @Value("${reverde.recovery.validation-enabled:true}") boolean validationEnabled) {
        this.restClient = loadBalancedBuilder.baseUrl(baseUrl).requestInterceptor((request, body, execution) -> {
            request.getHeaders().setBearerAuth(tokens.token());
            return execution.execute(request, body);
        }).build();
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
            restClient.get().uri(PROJECT_PATH, recoveryProjectId).retrieve().toBodilessEntity();
            log.info("Recovery project {} confirmed by recovery-service", recoveryProjectId);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new DomainNotFoundException("Recovery project " + recoveryProjectId + " was not found.");
            }
            throw new DependencyUnavailableException("recovery-service rejected the lookup: " + ex.getStatusCode(), ex);
        } catch (RestClientException | IllegalStateException ex) {
            throw new DependencyUnavailableException("recovery-service is unavailable", ex);
        }
    }
}
