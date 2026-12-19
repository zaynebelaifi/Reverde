package com.reverde.volunteer.client;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import com.reverde.volunteer.exception.DependencyUnavailableException;
import com.reverde.volunteer.exception.DomainNotFoundException;

/**
 * Synchronous contract with recovery-service: GET http://recovery-service/projects/{uuid}.
 * A fake recovery-service answers, so the test needs neither Eureka nor the real service.
 */
class RecoveryProjectClientTest {
    static final UUID PROJECT = UUID.fromString("3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11");
    static final String PROJECT_URL = "http://recovery-service/projects/" + PROJECT;

    private static ServiceTokenProvider tokens() {
        ServiceTokenProvider tokens = org.mockito.Mockito.mock(ServiceTokenProvider.class);
        org.mockito.Mockito.when(tokens.token()).thenReturn("test-token");
        return tokens;
    }

    MockRestServiceServer recoveryService;
    RecoveryProjectClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        recoveryService = MockRestServiceServer.bindTo(builder).build();
        client = new RecoveryProjectClient(tokens(), builder, "http://recovery-service", true);
    }

    @Test void acceptsAProjectThatRecoveryServiceKnows() {
        recoveryService.expect(requestTo(PROJECT_URL)).andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("{\"id\":\"" + PROJECT + "\",\"name\":\"Tabarka\"}", MediaType.APPLICATION_JSON));
        assertThatCode(() -> client.assertProjectExists(PROJECT)).doesNotThrowAnyException();
        recoveryService.verify();
    }

    @Test void unknownProjectBecomes404() {
        recoveryService.expect(requestTo(PROJECT_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> client.assertProjectExists(PROJECT))
            .isInstanceOf(DomainNotFoundException.class).hasMessageContaining(PROJECT.toString());
    }

    @Test void recoveryServiceErrorBecomes503() {
        recoveryService.expect(requestTo(PROJECT_URL)).andRespond(withServerError());
        assertThatThrownBy(() -> client.assertProjectExists(PROJECT)).isInstanceOf(DependencyUnavailableException.class);
    }

    @Test void timeoutBecomes503() {
        recoveryService.expect(requestTo(PROJECT_URL)).andRespond(withException(new SocketTimeoutException("Read timed out")));
        assertThatThrownBy(() -> client.assertProjectExists(PROJECT))
            .isInstanceOf(DependencyUnavailableException.class).hasMessageContaining("unavailable");
    }

    @Test void noProjectMeansNoRemoteCall() {
        assertThatCode(() -> client.assertProjectExists(null)).doesNotThrowAnyException();
        recoveryService.verify();
    }

    @Test void validationCanBeSwitchedOff() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RecoveryProjectClient offline = new RecoveryProjectClient(tokens(), builder, "http://recovery-service", false);
        assertThatCode(() -> offline.assertProjectExists(PROJECT)).doesNotThrowAnyException();
        server.verify();
    }
}
