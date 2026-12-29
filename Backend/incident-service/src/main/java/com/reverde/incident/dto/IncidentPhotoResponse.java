package com.reverde.incident.dto;

import com.reverde.incident.entity.PhotoAnalysisStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

@Schema(description = "Photo with its analysis")
public record IncidentPhotoResponse(
        @Schema(description = "Photo id", example = "10")
        Long id,
        @Schema(description = "Incident id", example = "25")
        Long incidentId,
        @Schema(description = "Name of the uploaded file", example = "fire.jpg")
        String originalName,
        @Schema(description = "Image type", example = "image/jpeg")
        String contentType,
        @Schema(description = "File size in bytes", example = "148022")
        long sizeBytes,
        @Schema(description = "When the server received the photo") Instant uploadedAt,
        @Schema(description = "When the app says the photo was taken, if it sent it") Instant capturedAt,
        @Schema(description = "Where the photo was taken, if the app sent it", example = "36.7775")
        Double captureLatitude,
        @Schema(description = "Where the photo was taken, if the app sent it", example = "8.6880")
        Double captureLongitude,
        @Schema(description = "LIVE_CAMERA (in-browser webcam) or FILE (phone camera or picked file)")
        com.reverde.incident.entity.PhotoSource source,
        @Schema(description = "Result of the photo analysis")
        Analysis analysis,
        @Schema(description = "Camera data found inside the file (EXIF), null until Analytics has read it")
        Camera camera,
        @Schema(description = "Other photos that are the same file or the same picture (re-saved, resized...)")
        List<DuplicateMatch> possibleDuplicates,
        @Schema(description = "Reasons to doubt that the photo was taken at this fire. Hints for the officer, not proof.")
        List<Warning> warnings) {

    public record Camera(
            @Schema(description = "Camera clock time written in the file") String takenAt,
            @Schema(description = "Camera brand", example = "Samsung")
            String make,
            @Schema(description = "Camera model", example = "Galaxy A54")
            String model,
            @Schema(description = "Location written in the file", example = "36.7775")
            Double latitude,
            @Schema(description = "Location written in the file", example = "8.6880")
            Double longitude,
            @Schema(description = "False is typical of internet images, screenshots and edited photos") boolean hasCameraData) {}

    public record Warning(
            @Schema(description = "NO_CAPTURE_TIME, TAKEN_LONG_BEFORE_UPLOAD, NO_CAPTURE_LOCATION, TAKEN_FAR_FROM_INCIDENT, "
                    + "NO_CAMERA_DATA, CAMERA_DATE_DIFFERS, CAMERA_GPS_FAR, SAME_PHOTO_ELSEWHERE") String code,
            @Schema(description = "Explanation for the officer")
            String message) {}

    public record Analysis(
            @Schema(description = "PENDING, DONE or FAILED", example = "DONE")
            PhotoAnalysisStatus status,
            @Schema(description = "FIRE or NO_FIRE (SMOKE if the model has it); null until analysed") String label,
            @Schema(description = "Model confidence 0-1 about the image content, not proof of the incident")
            Double confidence,
            @Schema(description = "Model that analysed the photo", example = "fire-resnet18-v1")
            String modelVersion,
            @Schema(description = "When the photo was analysed", example = "2026-12-28T14:21:00Z")
            Instant analyzedAt,
            @Schema(description = "Hint for the officer: FIRE_LIKELY, NEEDS_REVIEW, PENDING or FAILED. "
                    + "The officer always decides; nothing is verified automatically.") String review,
            @Schema(description = "Why the analysis is pending or failed") String error) {}

    public record DuplicateMatch(
            @Schema(description = "Id of the other photo", example = "10")
            Long photoId,
            @Schema(description = "Incident id", example = "25")
            Long incidentId,
            @Schema(description = "SAME_FILE (identical bytes) or SAME_PICTURE (same look, different file)")
            String match,
            @Schema(description = "Fingerprint difference in bits: 0 identical, 10 or less = same picture")
            int distance) {}
}
