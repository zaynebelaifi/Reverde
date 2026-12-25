package com.reverde.resource.client;

import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * OpenFeign client of recovery-service. The name is the Eureka service name: no host or port in the code.
 * Timeouts: {@code spring.cloud.openfeign.client.config.recovery-service} in application.yml.
 */
@FeignClient(name = "recovery-service", configuration = RecoveryServiceApiConfig.class)
public interface RecoveryServiceApi {

    /** 200 if the project exists, 404 if not. Only the status is used, so the body is not read. */
    @GetMapping("/projects/{projectId}")
    void getProject(@PathVariable("projectId") UUID projectId);
}
