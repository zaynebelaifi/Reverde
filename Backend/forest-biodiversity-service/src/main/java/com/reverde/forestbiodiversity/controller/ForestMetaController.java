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
            layer("biodiversityScore", "Biodiversity score", "GBIF", "Distinct observed species / maximum cell richness × 100; at least 10 occurrences", "biodiversity_score"),
            layer("forestCoverPct", "Tree cover (2021)", "ESA WorldCover 2021 v200", "Area-weighted sample of tree and mangrove classes; approximate mapped estimate", "forest_cover_pct"),
            layer("protectedAreaPct", "Mapped protected coverage", "OpenStreetMap", "Union of mapped protected polygons intersecting each cell / cell area × 100", "protected_area_pct"),
            layer("treeCoverLossHa", "Mapped tree loss (2001–2025)", "Hansen/UMD/Google/USGS/NASA", "Area-weighted sampled loss footprint in hectares; approximate mapped estimate", "tree_cover_loss_ha"),
            layer("observationCount", "Occurrences", "GBIF", "Imported occurrence count; sampling effort is not abundance", "observation_count"),
            layer("speciesRichness", "Observed species richness", "GBIF", "Distinct scientific names in each H3 cell", "species_richness")
        );
    }

    private Map<String,Object> layer(String id, String label, String source, String formula, String column) {
        boolean populated = jdbc.queryForObject("SELECT count(*) FROM hex_cell WHERE " + column + " IS NOT NULL", Integer.class) > 0;
        return Map.of("id",id,"label",label,"source",source,"formula",formula,"status",populated ? "available" : "not imported");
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
