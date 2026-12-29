package com.reverde.firerisk.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.reverde.firerisk.dto.CalculateRiskRequest;
import com.reverde.firerisk.dto.CalculatedRiskResponse;
import com.reverde.firerisk.service.RiskCalculationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Risk assessments", description = "Fire risk of the forest zones, from 0 to 100. Everyone signed in can read; officers and admins can change.")
@RequestMapping("/risk-assessments/calculate")
public class RiskCalculationController {
    private final RiskCalculationService service;

    public RiskCalculationController(RiskCalculationService service) {
        this.service = service;
    }

    /** Creates a RiskAssessment for a stored WeatherRecord using Analytics (or the local fallback). */
    @Operation(summary = "Calculate the risk from a weather record",
            description = "Officer or admin. Analytics predicts the score; if it is not available, local rules are used. Calculating the same record again updates its assessment.")
    @ApiResponse(responseCode = "201", description = "Calculated", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "weatherRecordId is missing or not positive")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Weather record or forest zone not found")
    @ApiResponse(responseCode = "409", description = "The weather record has no forest zone")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CalculatedRiskResponse calculate(@Valid @RequestBody CalculateRiskRequest request) {
        return service.calculate(request.weatherRecordId());
    }
}
