package com.reverde.resource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** Requests of the API tests come from an officer authenticated by the Gateway. */
@TestConfiguration
public class ResourceTestIdentity {
    @Bean
    MockMvcBuilderCustomizer testGatewayIdentity() {
        return builder -> builder.defaultRequest(get("/").header("X-User-Id", "test-officer").header("X-User-Role", "OFFICER"));
    }
}
