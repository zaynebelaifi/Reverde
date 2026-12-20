package com.reverde.recovery.config;

import com.reverde.recovery.client.ServiceTokenProvider;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IncidentTokenConfig {
    @Bean
    RequestInterceptor incidentServiceToken(ServiceTokenProvider tokens) {
        return request -> request.header("Authorization", "Bearer " + tokens.token());
    }
}
