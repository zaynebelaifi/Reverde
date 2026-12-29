package com.reverde.volunteer;

import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Existing API integration tests represent an officer authenticated by the Gateway. */
@TestConfiguration
public class VolunteerTestIdentity {
    @Bean
    MockMvcBuilderCustomizer testGatewayIdentity() {
        return builder -> builder.defaultRequest(get("/").header("X-User-Id", "test-officer")
            .header("X-User-Name", "Test Officer").header("X-User-Email", "officer@example.tn").header("X-User-Role", "OFFICER"));
    }
}
