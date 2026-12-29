package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Reports that are probably the same fire")
public record SameFireResponse(
        @Schema(description = "Incident id", example = "25")
        Long incidentId,
        @Schema(description = "Other incidents that probably describe the same fire; the officer decides")
        List<IncidentSummary> possibleSameFire,
        @Schema(description = "Largest distance between two reports of the group, in km") double maxSpreadKm,
        @Schema(description = "Incidents from the day before to the day after that were compared") int reportsCompared,
        @Schema(description = "Largest distance used for the comparison, in km", example = "2")
        double maxDistanceKm) {}
