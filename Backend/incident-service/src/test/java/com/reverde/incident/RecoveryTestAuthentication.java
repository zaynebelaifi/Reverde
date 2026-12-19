package com.reverde.incident;

import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Authenticated Recovery client for integration endpoint tests. */
final class RecoveryTestAuthentication {
    private RecoveryTestAuthentication() {}
    static RequestPostProcessor serviceJwt() {
        return SecurityMockMvcRequestPostProcessors.jwt()
            .jwt(token -> token.claim("azp", "recovery-service"));
    }
}
