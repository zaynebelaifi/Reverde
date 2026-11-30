package com.reverde.firerisk.controller;

import com.reverde.firerisk.dto.WeatherRecordRequest;
import com.reverde.firerisk.dto.WeatherRecordResponse;
import com.reverde.firerisk.entity.WeatherRecord;
import com.reverde.firerisk.repository.WeatherRecordRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/weather-records")
public class WeatherRecordController {
    private final WeatherRecordRepository repository;

    public WeatherRecordController(WeatherRecordRepository repository) { this.repository = repository; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WeatherRecordResponse create(@Valid @RequestBody WeatherRecordRequest request) {
        return toResponse(repository.save(apply(new WeatherRecord(), request)));
    }

    @GetMapping
    public List<WeatherRecordResponse> list() { return repository.findAll().stream().map(this::toResponse).toList(); }

    @GetMapping("/{id}")
    public WeatherRecordResponse get(@PathVariable Long id) { return toResponse(find(id)); }

    @PutMapping("/{id}")
    public WeatherRecordResponse update(@PathVariable Long id, @Valid @RequestBody WeatherRecordRequest request) {
        return toResponse(repository.save(apply(find(id), request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { repository.delete(find(id)); }

    private WeatherRecord find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Weather record not found"));
    }

    private WeatherRecord apply(WeatherRecord entity, WeatherRecordRequest request) {
        entity.setForestZone(request.forestZone());
        entity.setTemperatureCelsius(request.temperatureCelsius());
        entity.setHumidityPercent(request.humidityPercent());
        entity.setWindSpeedKph(request.windSpeedKph());
        entity.setRainfallMm(request.rainfallMm());
        entity.setRecordedAt(request.recordedAt());
        return entity;
    }

    private WeatherRecordResponse toResponse(WeatherRecord entity) {
        return new WeatherRecordResponse(entity.getId(), entity.getForestZone(), entity.getTemperatureCelsius(),
                entity.getHumidityPercent(), entity.getWindSpeedKph(), entity.getRainfallMm(), entity.getRecordedAt());
    }
}