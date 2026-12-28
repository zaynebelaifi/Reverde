package com.reverde.resource.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.reverde.resource.config.ResourceProperties;
import com.reverde.resource.exception.DependencyUnavailableException;
import com.reverde.resource.exception.ResourceNotFoundException;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.Request;
import feign.Retryer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.support.SpringMvcContract;
import org.springframework.web.client.RestClientException;

/**
 * Synchronous contract with recovery-service: GET /projects/{uuid} through OpenFeign.
 * A small local HTTP server plays recovery-service, so the test needs neither Eureka nor the real service.
 */
class RecoveryProjectClientTest {

    static final UUID PROJECT = UUID.fromString("3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11");

    final List<String> calls = new CopyOnWriteArrayList<>();
    final ServiceTokenProvider tokens = mock(ServiceTokenProvider.class);
    volatile int status = 200;
    volatile long delayMillis;
    HttpServer recoveryService;

    @BeforeEach
    void setUp() throws IOException {
        when(tokens.token()).thenReturn("test-token");
        recoveryService = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        recoveryService.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        }));
        recoveryService.createContext("/", exchange -> {
            calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization"));
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            byte[] body = "{\"name\":\"Tabarka\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        recoveryService.start();
    }

    @AfterEach
    void tearDown() {
        recoveryService.stop(0);
    }

    private RecoveryProjectClient client(boolean validationEnabled) {
        RecoveryServiceApi api = Feign.builder()
                .contract(new SpringMvcContract())
                .retryer(Retryer.NEVER_RETRY)
                .options(new Request.Options(500, TimeUnit.MILLISECONDS, 500, TimeUnit.MILLISECONDS, true))
                .requestInterceptor(new RecoveryServiceApiConfig().recoveryServiceToken(tokens))
                .target(RecoveryServiceApi.class,
                        "http://" + recoveryService.getAddress().getAddress().getHostAddress() + ":"
                                + recoveryService.getAddress().getPort());
        return new RecoveryProjectClient(api,
                new ResourceProperties(new ResourceProperties.Recovery(validationEnabled), null));
    }

    @Test
    void theClientUsesTheEurekaServiceName() {
        assertThat(RecoveryServiceApi.class.getAnnotation(FeignClient.class).name()).isEqualTo("recovery-service");
    }

    @Test
    void acceptsAProjectThatRecoveryServiceKnows() {
        assertThatCode(() -> client(true).assertProjectExists(PROJECT)).doesNotThrowAnyException();

        assertThat(calls).containsExactly("GET /projects/" + PROJECT + " Bearer test-token");
    }

    @Test
    void unknownProjectBecomes404() {
        status = 404;

        assertThatThrownBy(() -> client(true).assertProjectExists(PROJECT))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(PROJECT.toString());
    }

    @Test
    void recoveryServiceFailureBecomes503() {
        status = 500;

        assertThatThrownBy(() -> client(true).assertProjectExists(PROJECT))
                .isInstanceOf(DependencyUnavailableException.class);
    }

    @Test
    void refusedTokenBecomes503() {
        status = 403;

        assertThatThrownBy(() -> client(true).assertProjectExists(PROJECT))
                .isInstanceOf(DependencyUnavailableException.class)
                .hasMessageContaining("403");
    }

    @Test
    void slowRecoveryServiceBecomes503() {
        delayMillis = Duration.ofSeconds(2).toMillis();

        assertThatThrownBy(() -> client(true).assertProjectExists(PROJECT))
                .isInstanceOf(DependencyUnavailableException.class);
    }

    @Test
    void stoppedRecoveryServiceBecomes503() {
        RecoveryProjectClient client = client(true);
        recoveryService.stop(0);

        assertThatThrownBy(() -> client.assertProjectExists(PROJECT))
                .isInstanceOf(DependencyUnavailableException.class);
    }

    @Test
    void missingServiceTokenBecomes503WithoutCallingRecoveryService() {
        when(tokens.token()).thenThrow(new RestClientException("Keycloak is down"));

        assertThatThrownBy(() -> client(true).assertProjectExists(PROJECT))
                .isInstanceOf(DependencyUnavailableException.class);
        assertThat(calls).isEmpty();
    }

    @Test
    void noProjectMeansNoRemoteCall() {
        assertThatCode(() -> client(true).assertProjectExists(null)).doesNotThrowAnyException();
        assertThat(calls).isEmpty();
    }

    @Test
    void validationCanBeSwitchedOff() {
        assertThatCode(() -> client(false).assertProjectExists(PROJECT)).doesNotThrowAnyException();
        assertThat(calls).isEmpty();
    }
}
