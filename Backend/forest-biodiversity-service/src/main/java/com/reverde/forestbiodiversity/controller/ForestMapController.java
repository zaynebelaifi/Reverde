package com.reverde.forestbiodiversity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/forest/map")
public class ForestMapController {
    private static final Set<String> PERCENTILES = Set.of("all", "top20", "top10", "top5");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final boolean demo;

    public ForestMapController(JdbcTemplate jdbc, ObjectMapper mapper,
                               @Value("${forest.map.demo:false}") boolean demo) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.demo = demo;
    }

    @GetMapping(value = "/hexes", produces = "application/geo+json")
    public Map<String, Object> hexes(@RequestParam(defaultValue = "5") int res,
                                     @RequestParam(defaultValue = "biodiversityScore") String metric,
                                     @RequestParam(required = false) Double minLng,
                                     @RequestParam(required = false) Double minLat,
                                     @RequestParam(required = false) Double maxLng,
                                     @RequestParam(required = false) Double maxLat,
                                     @RequestParam(defaultValue = "all") String percentile) {
        if (res != 5 && res != 6) throw new IllegalArgumentException("res must be 5 or 6");
        if (!PERCENTILES.contains(percentile)) throw new IllegalArgumentException("unsupported percentile");
        var metricColumn = metricColumn(metric);
        var sql = demo ? """
            WITH ranked AS (
                SELECT h3_index, governorate, forest_cover_pct, biodiversity_score,
                       observation_count, source, boundary,
                       percent_rank() OVER (ORDER BY %s DESC NULLS LAST) AS metric_rank
                FROM hex_cell WHERE resolution = ?
            """.formatted(metricColumn) : """
            WITH ranked AS (
                SELECT h3_index, governorate, forest_cover_pct, biodiversity_score,
                       observation_count, source, boundary,
                       percent_rank() OVER (ORDER BY %s DESC NULLS LAST) AS metric_rank
                FROM hex_cell WHERE resolution = ?
            """.formatted(metricColumn);
        var args = new ArrayList<Object>();
        args.add(res);
        if (!demo && minLng != null && minLat != null && maxLng != null && maxLat != null) {
            sql += " AND boundary && ST_MakeEnvelope(?, ?, ?, ?, 4326)";
            args.addAll(List.of(minLng, minLat, maxLng, maxLat));
        }
        sql += ") SELECT h3_index, governorate, forest_cover_pct, biodiversity_score, "
            + "observation_count, source, " + (demo ? "boundary" : "ST_AsGeoJSON(boundary)") + " AS geometry FROM ranked";
        if (!"all".equals(percentile)) sql += " WHERE metric_rank < ?";
        sql += " ORDER BY metric_rank, h3_index";
        if (!"all".equals(percentile)) args.add(percentileLimit(percentile));

        var features = jdbc.query(sql, (rs, rowNum) -> feature(rs), args.toArray());
        return Map.of("type", "FeatureCollection", "features", features, "resolution", res,
            "metric", metric, "percentile", percentile,
            "demoData", features.stream().anyMatch(f -> "DEMO".equals(((Map<?, ?>) f.get("properties")).get("source"))));
    }

    @GetMapping(value = "/areas", produces = "application/geo+json")
    public Map<String, Object> areas(@RequestParam(defaultValue = "governorate") String level) {
        if (!Set.of("governorate", "delegation").contains(level)) {
            throw new IllegalArgumentException("level must be governorate or delegation");
        }
        var features = jdbc.query("""
            SELECT id, code, name, name_ar, %s AS geometry
            FROM administrative_area WHERE level = ? ORDER BY name
            """.formatted(demo ? "geometry" : "ST_AsGeoJSON(geometry)"), (rs, rowNum) -> {
            var feature = new LinkedHashMap<String, Object>();
            feature.put("type", "Feature");
            feature.put("id", rs.getLong("id"));
            feature.put("geometry", json(rs.getString("geometry")));
            var properties = new LinkedHashMap<String, Object>();
            properties.put("code", rs.getString("code"));
            properties.put("name", rs.getString("name"));
            properties.put("nameAr", rs.getString("name_ar"));
            feature.put("properties", properties);
            return feature;
        }, level);
        return Map.of("type", "FeatureCollection", "features", features, "level", level);
    }

    @GetMapping("/cell/{h3Index}")
    public Map<String, Object> cell(@PathVariable String h3Index) {
        return jdbc.queryForObject("""
            SELECT h3_index, governorate, delegation, forest_cover_pct, biodiversity_score,
                   observation_count, source, source_id, %s AS geometry
            FROM hex_cell WHERE h3_index = ?
            """.formatted(demo ? "boundary" : "ST_AsGeoJSON(boundary)"), (rs, rowNum) -> {
                var cell = new LinkedHashMap<String, Object>();
                cell.put("h3Index", rs.getString("h3_index"));
                cell.put("governorate", rs.getString("governorate"));
                cell.put("delegation", rs.getString("delegation"));
                cell.put("forestCoverPct", rs.getObject("forest_cover_pct"));
                cell.put("biodiversityScore", rs.getObject("biodiversity_score"));
                cell.put("observationCount", rs.getInt("observation_count"));
                cell.put("source", rs.getString("source"));
                cell.put("sourceId", rs.getString("source_id"));
                cell.put("geometry", json(rs.getString("geometry")));
                return cell;
            }, h3Index);
    }

    private Map<String, Object> feature(java.sql.ResultSet rs) throws java.sql.SQLException {
        var feature = new LinkedHashMap<String, Object>();
        feature.put("type", "Feature");
        feature.put("id", rs.getString("h3_index"));
        feature.put("geometry", json(rs.getString("geometry")));
        var properties = new LinkedHashMap<String, Object>();
        properties.put("h3Index", rs.getString("h3_index"));
        properties.put("governorate", rs.getString("governorate"));
        properties.put("forestCoverPct", rs.getObject("forest_cover_pct"));
        properties.put("biodiversityScore", rs.getObject("biodiversity_score"));
        properties.put("observationCount", rs.getInt("observation_count"));
        properties.put("source", rs.getString("source"));
        feature.put("properties", properties);
        return feature;
    }

    private Object json(String value) {
        try { return mapper.readValue(value, Object.class); }
        catch (Exception ignored) { return Map.of("type", "Polygon", "coordinates", List.of()); }
    }

    private String metricColumn(String metric) {
        return switch (metric) {
            case "biodiversityScore" -> "biodiversity_score";
            case "forestCoverPct" -> "forest_cover_pct";
            case "observationCount" -> "observation_count";
            default -> throw new IllegalArgumentException("unsupported metric");
        };
    }

    private double percentileLimit(String percentile) {
        return switch (percentile) {
            case "top20" -> .20;
            case "top10" -> .10;
            case "top5" -> .05;
            default -> 1;
        };
    }
}
