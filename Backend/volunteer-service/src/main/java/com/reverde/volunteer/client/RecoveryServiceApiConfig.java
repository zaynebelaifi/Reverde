package com.reverde.volunteer.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;

/** Used only by {@link RecoveryServiceApi}. No @Configuration, so the token is never added to another client. */
public class RecoveryServiceApiConfig {
    /** recovery-service is protected: every call carries the service token of volunteer-service. */
    @Bean
    RequestInterceptor recoveryServiceToken(ServiceTokenProvider tokens) {
        return request -> request.header("Authorization", "Bearer " + tokens.token());
    }
}
