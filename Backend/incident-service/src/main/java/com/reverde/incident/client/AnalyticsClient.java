package com.reverde.incident.client;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class AnalyticsClient {
    private final RestClient client;

    public AnalyticsClient(@Qualifier("analyticsRestClientBuilder") RestClient.Builder builder,
                           @Value("${reverde.analytics.base-url:http://analytics-service}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    public Prediction predict(byte[] image, String fileName, String contentType) {
        return call(() -> client.post().uri("/predict/fire-image").contentType(MediaType.MULTIPART_FORM_DATA)
                .body(multipart(image, fileName, contentType)).retrieve().body(Prediction.class));
    }

    public Fingerprint fingerprint(byte[] image, String fileName, String contentType) {
        return call(() -> client.post().uri("/photos/fingerprint")
                .contentType(MediaType.MULTIPART_FORM_DATA).body(multipart(image, fileName, contentType))
                .retrieve().body(Fingerprint.class));
    }

    public GroupingResult group(GroupingRequest request) {
        return call(() -> client.post().uri("/incidents/group").contentType(MediaType.APPLICATION_JSON)
                .body(request).retrieve().body(GroupingResult.class));
    }

    private static org.springframework.util.MultiValueMap<String, org.springframework.http.HttpEntity<?>> multipart(
            byte[] image, String fileName, String contentType) {
        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("image", new ByteArrayResource(image) {
            @Override
            public String getFilename() {
                return fileName;
            }
        }).filename(fileName).contentType(MediaType.parseMediaType(contentType));
        return body.build();
    }

    private static <T> T call(java.util.function.Supplier<T> request) {
        T result;
        try {
            result = request.get();
        } catch (HttpClientErrorException exception) {
            throw new Rejected(exception.getStatusCode().value() + " " + exception.getResponseBodyAsString());
        } catch (RestClientException | IllegalStateException exception) {
            throw new Unavailable(exception.getMessage());
        }
        if (result == null) {
            throw new Unavailable("analytics-service returned an empty response");
        }
        return result;
    }

    public record Prediction(String label, Double confidence, Map<String, Double> probabilities,
                             String modelVersion, Instant analyzedAt, String fingerprint, Camera camera) {}

    public record Fingerprint(String fingerprint, String algorithm, Camera camera) {}

    public record Camera(String takenAt, String cameraMake, String cameraModel, Double latitude, Double longitude,
                         Boolean hasCameraData) {}

    public record Report(Long id, Double latitude, Double longitude, String occurredAt) {}

    public record GroupingRequest(List<Report> reports, double maxDistanceKm, double maxHoursApart) {}

    public record Group(int groupId, List<Long> incidentIds, int size, boolean likelySameFire, double maxSpreadKm) {}

    public record GroupingResult(List<Group> groups) {}

    public static class Unavailable extends RuntimeException {
        public Unavailable(String message) {
            super(message);
        }
    }

    public static class Rejected extends RuntimeException {
        public Rejected(String message) {
            super(message);
        }
    }
}
