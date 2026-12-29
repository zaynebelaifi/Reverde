package com.reverde.forestbiodiversity.controller;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/forest")
public class ForestMetaController {
    private final JdbcTemplate jdbc;

    public ForestMetaController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/meta/layers")
    public List<Map<String, Object>> layers() {
        return List.of(
            Map.of("id", "biodiversityScore", "label", "Biodiversity score", "formula", "Percentile of species richness among forested cells", "minimumObservations", 10, "status", "demo"),
            Map.of("id", "forestCoverPct", "label", "Forest cover", "formula", "Tree-cover pixels / cell pixels × 100", "source", "ESA WorldCover", "status", "planned"),
            Map.of("id", "protectedAreaPct", "label", "Protected areas", "formula", "Protected-area intersection / cell area × 100", "source", "OpenStreetMap Overpass", "status", "planned"),
            Map.of("id", "observationCount", "label", "Observations", "formula", "Count of imported occurrences", "limitation", "Sampling effort is not abundance", "status", "demo")
        );
    }

    @GetMapping("/meta/freshness")
    public List<Map<String, Object>> freshness() {
        return jdbc.query("""
            SELECT name, url, license, attribution, last_success
            FROM data_source ORDER BY name
            """, (rs, rowNum) -> {
                var source = new LinkedHashMap<String, Object>();
                source.put("name", rs.getString("name"));
                source.put("url", rs.getString("url"));
                source.put("license", rs.getString("license"));
                source.put("attribution", rs.getString("attribution"));
                source.put("lastSuccess", rs.getObject("last_success") == null ? "never" : rs.getObject("last_success"));
                return source;
            });
    }
}
