package com.reverde.firerisk.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.reverde.firerisk.dto.WeatherRecordRequest;
import com.reverde.firerisk.dto.WeatherRecordResponse;
import com.reverde.firerisk.service.WeatherRecordService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Weather records", description = "Weather observations of the forest zones. Everyone signed in can read; officers and admins can change.")
@RequestMapping("/weather-records")
public class WeatherRecordController {
    private final WeatherRecordService service;

    public WeatherRecordController(WeatherRecordService service) {
        this.service = service;
    }

    @Operation(summary = "Add a weather record",
            description = "Officer or admin. The forest zone is checked with Forest & Biodiversity.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Forest zone not found")
    @ApiResponse(responseCode = "502", description = "Forest & Biodiversity sent an invalid answer")
    @ApiResponse(responseCode = "503", description = "Forest & Biodiversity is not available")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WeatherRecordResponse create(@Valid @RequestBody WeatherRecordRequest request) {
        return service.create(request);
    }

    @Operation(summary = "List weather records",
            description = "All weather records.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public List<WeatherRecordResponse> list() {
        return service.list();
    }

    @Operation(summary = "Get a weather record",
            description = "One weather record.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Weather record not found")
    @GetMapping("/{id}")
    public WeatherRecordResponse get(@Parameter(description = "Weather record id", example = "1") @PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Edit a weather record",
            description = "Officer or admin. The forest zone is checked only when it changes.")
    @ApiResponse(responseCode = "200", description = "Updated", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid data: the errors field lists what to correct")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Weather record or forest zone not found")
    @ApiResponse(responseCode = "502", description = "Forest & Biodiversity sent an invalid answer")
    @ApiResponse(responseCode = "503", description = "Forest & Biodiversity is not available")
    @PutMapping("/{id}")
    public WeatherRecordResponse update(@Parameter(description = "Weather record id", example = "1") @PathVariable Long id,
            @Valid @RequestBody WeatherRecordRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Delete a weather record",
            description = "Officer or admin. Refused while a risk assessment uses it.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "403", description = "Only an officer or admin can do this")
    @ApiResponse(responseCode = "404", description = "Weather record not found")
    @ApiResponse(responseCode = "409", description = "A risk assessment uses this weather record")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Weather record id", example = "1") @PathVariable Long id) {
        service.delete(id);
    }
}