package com.reverde.volunteer.client;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Obtains short-lived client-credentials tokens for one outbound service identity. */
@Component
public class ServiceTokenProvider {
    private final RestClient http = RestClient.create();
    private final String tokenUri;
    private final String clientId;
    private final String secret;
    private String cached;
    private Instant expires = Instant.EPOCH;

    public ServiceTokenProvider(
        @Value("${reverde.security.token-uri:http://localhost:8180/realms/reverde/protocol/openid-connect/token}") String tokenUri,
        @Value("${spring.application.name}") String clientId,
        @Value("${reverde.security.client-secret:}") String secret) {
        this.tokenUri = tokenUri;
        this.clientId = clientId;
        this.secret = secret;
    }

    public synchronized String token() {
        if (cached != null && Instant.now().plusSeconds(30).isBefore(expires)) return cached;
        if (secret.isBlank()) throw new RestClientException("Keycloak client secret is not configured for " + clientId);
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        TokenReply reply = http.post().uri(tokenUri).contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form).retrieve().body(TokenReply.class);
        if (reply == null || reply.access_token() == null || reply.expires_in() <= 0)
            throw new RestClientException("Keycloak returned an invalid token response.");
        cached = reply.access_token();
        expires = Instant.now().plusSeconds(reply.expires_in());
        return cached;
    }

    private record TokenReply(String access_token, long expires_in) { }
}
