package com.reverde.forestbiodiversity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api/v1/forest/map")
public class ForestMapController {
    private static final Set<String> PERCENTILES = Set.of("all", "top20", "top10", "top5");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final boolean demo;
    private final RestClient gbif = RestClient.builder().baseUrl("https://api.gbif.org/v1").build();

    public ForestMapController(JdbcTemplate jdbc, ObjectMapper mapper,
                               @Value("${forest.map.demo:false}") boolean demo) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.demo = demo;
    }

    @GetMapping(value = "/boundaries", produces = "application/geo+json")
    public Map<String, Object> boundaries() {
        try (InputStream stream = getClass().getResourceAsStream("/data/tunisia-governorates.geojson")) {
            if (stream == null) throw new IllegalStateException("Tunisia boundary dataset is missing");
            @SuppressWarnings("unchecked") Map<String, Object> data = mapper.readValue(stream, Map.class);
            data.put("source", "Riate Lab / Tunisia open administrative boundaries");
            data.put("attribution", "Boundary data © Riate Lab; derived from open geographic data");
            return data;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read Tunisia boundary dataset", ex);
        }
    }

    @GetMapping("/live-species")
    public Map<String, Object> liveSpecies(@RequestParam(defaultValue = "12") int limit) {
        if (limit < 1 || limit > 50) throw new IllegalArgumentException("limit must be between 1 and 50");
        try {
            List<Map<String, Object>> stored = jdbc.query("""
                SELECT o.source_id AS key, o.scientific_name AS "scientificName",
                       o.common_name AS "commonName", o.latitude, o.longitude,
                       o.license, o.source, COALESCE(s.type, 'Other') AS category
                FROM species_occurrence o
                LEFT JOIN species s ON s.source_id = 'species:' || o.species_key
                ORDER BY o.recorded_at DESC LIMIT ?
                """, (rs, rowNum) -> {
                    var record = new LinkedHashMap<String, Object>();
                    record.put("key", rs.getString("key"));
                    record.put("scientificName", rs.getString("scientificName"));
                    record.put("commonName", rs.getString("commonName"));
                    record.put("latitude", rs.getDouble("latitude"));
                    record.put("longitude", rs.getDouble("longitude"));
                    record.put("license", rs.getString("license"));
                    record.put("source", rs.getString("source"));
                    record.put("category", rs.getString("category"));
                    return record;
                }, limit);
            if (!stored.isEmpty()) return Map.of("source", "GBIF", "license", "Per-record license; attribution required", "records", stored);
        } catch (RuntimeException ignored) {
            // Demo databases created before V6 can still use the live GBIF fallback.
        }

        try {
            Map<?, ?> response = gbif.get().uri(uri -> uri.path("/occurrence/search")
                .queryParam("country", "TN").queryParam("hasCoordinate", "true")
                .queryParam("hasGeospatialIssue", "false").queryParam("limit", limit)
                .queryParam("offset", 0).build()).retrieve().body(Map.class);
            List<Map<String, Object>> records = new ArrayList<>();
            Object raw = response == null ? null : response.get("results");
            if (raw instanceof List<?> results) for (Object item : results) {
                if (!(item instanceof Map<?, ?> result) || result.get("scientificName") == null) continue;
                var record = new LinkedHashMap<String, Object>();
                record.put("key", result.get("key"));
                record.put("scientificName", result.get("scientificName"));
                record.put("commonName", result.get("vernacularName"));
                record.put("latitude", result.get("decimalLatitude"));
                record.put("longitude", result.get("decimalLongitude"));
                record.put("license", result.get("license"));
                record.put("source", "GBIF");
                records.add(record);
            }
            return Map.of("source", "GBIF", "license", "Per-record license; attribution required", "records", records);
        } catch (RuntimeException ex) {
            return Map.of("source", "GBIF", "records", List.of(), "status", "unavailable", "message", "GBIF could not be reached; no species were fabricated.");
        }
    }

    @GetMapping("/fire-hotspots")
    public Map<String, Object> fireHotspots(@RequestParam(defaultValue = "2") int days) {
        if (days < 1 || days > 10) throw new IllegalArgumentException("days must be between 1 and 10");
        try {
            Object lastSuccess = jdbc.queryForObject(
                "SELECT last_success FROM data_source WHERE name='NASA FIRMS'", Object.class);
            int testRecords = jdbc.queryForObject(
                "SELECT count(*) FROM fire_hotspot WHERE source='TEST-FIRMS'", Integer.class);
            if (lastSuccess == null && testRecords == 0)
                return Map.of("source", "NASA FIRMS", "status", "unavailable",
                    "records", List.of(), "message", "NASA FIRMS has not completed a successful ingestion.");
            List<Map<String, Object>> records = jdbc.query("""
                SELECT source_id, detected_at, latitude, longitude, confidence,
                       satellite, brightness, frp, day_night, source
                FROM fire_hotspot
                WHERE detected_at >= CURRENT_TIMESTAMP - (? * INTERVAL '1 day') AND detected_at <= CURRENT_TIMESTAMP
                ORDER BY detected_at DESC
                """, (rs, rowNum) -> {
                    var record = new LinkedHashMap<String, Object>();
                    record.put("sourceId", rs.getString("source_id"));
                    record.put("detectedAt", rs.getObject("detected_at"));
                    record.put("latitude", rs.getDouble("latitude"));
                    record.put("longitude", rs.getDouble("longitude"));
                    record.put("confidence", rs.getString("confidence"));
                    record.put("satellite", rs.getString("satellite"));
                    record.put("brightness", rs.getObject("brightness"));
                    record.put("frp", rs.getObject("frp"));
                    record.put("dayNight", rs.getString("day_night"));
                    record.put("source", rs.getString("source"));
                    return record;
                }, days);
            return Map.of("source", testRecords > 0 ? "TEST-FIRMS" : "NASA FIRMS",
                "attribution", testRecords > 0
                    ? "TEST-FIRMS · synthetic test alerts for UI verification"
                    : "NASA FIRMS · VIIRS satellite detections",
                "status", records.isEmpty() ? "empty" : "live", "records", records);
        } catch (RuntimeException ex) {
            return Map.of("source", "NASA FIRMS", "status", "unavailable",
                "records", List.of(), "message", "Satellite fire detections are unavailable.");
        }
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
                  protected_area_pct, tree_cover_loss_ha, species_richness,
                  threatened_species_count, fire_pressure, species_at_risk,
                  observation_count, source, boundary,
                       percent_rank() OVER (ORDER BY %s DESC NULLS LAST) AS metric_rank
                FROM hex_cell WHERE resolution = ?
            """.formatted(metricColumn) : """
            WITH ranked AS (
           SELECT h3_index, governorate, forest_cover_pct, biodiversity_score,
                  protected_area_pct, tree_cover_loss_ha, species_richness,
                  threatened_species_count, fire_pressure, species_at_risk,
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
            + "protected_area_pct, tree_cover_loss_ha, species_richness, threatened_species_count, fire_pressure, species_at_risk, "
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
               protected_area_pct, tree_cover_loss_ha, species_richness,
               threatened_species_count, fire_pressure, species_at_risk,
               observation_count, source, source_id, %s AS geometry, %s AS metric_metadata
            FROM hex_cell WHERE h3_index = ?
            """.formatted(demo ? "boundary" : "ST_AsGeoJSON(boundary)", demo ? "'{}'" : "metric_metadata::text"), (rs, rowNum) -> {
                var cell = new LinkedHashMap<String, Object>();
                cell.put("h3Index", rs.getString("h3_index"));
                cell.put("governorate", rs.getString("governorate"));
                cell.put("delegation", rs.getString("delegation"));
        cell.put("forestCoverPct", rs.getObject("forest_cover_pct"));
        cell.put("biodiversityScore", rs.getObject("biodiversity_score"));
        cell.put("protectedAreaPct", rs.getObject("protected_area_pct"));
        cell.put("treeCoverLossHa", rs.getObject("tree_cover_loss_ha"));
        cell.put("speciesRichness", rs.getObject("species_richness"));
        cell.put("threatenedSpeciesCount", rs.getObject("threatened_species_count"));
        cell.put("firePressure", rs.getObject("fire_pressure"));
        cell.put("speciesAtRisk", rs.getObject("species_at_risk"));
                cell.put("observationCount", rs.getInt("observation_count"));
                cell.put("source", rs.getString("source"));
                cell.put("sourceId", rs.getString("source_id"));
                cell.put("metricMetadata", json(rs.getString("metric_metadata")));
                cell.put("geometry", json(rs.getString("geometry")));
                return cell;
            }, h3Index);
    }

    @GetMapping("/area/{id}")
    public Map<String, Object> area(@PathVariable Long id) {
        return jdbc.queryForObject("""
            SELECT id, level, code, name, name_ar, source, source_id, %s AS geometry
            FROM administrative_area WHERE id = ?
            """.formatted(demo ? "geometry" : "ST_AsGeoJSON(geometry)"), (rs, rowNum) -> {
            var result = new LinkedHashMap<String, Object>();
            result.put("id", rs.getLong("id"));
            result.put("level", rs.getString("level"));
            result.put("code", rs.getString("code"));
            result.put("name", rs.getString("name"));
            result.put("nameAr", rs.getString("name_ar"));
            result.put("source", rs.getString("source"));
            result.put("sourceId", rs.getString("source_id"));
            result.put("geometry", json(rs.getString("geometry")));
            return result;
        }, id);
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(@RequestParam String q) {
        if (q == null || q.isBlank()) return List.of();
        String like = "%" + q.trim().toLowerCase() + "%";
        return jdbc.query("""
            SELECT 'governorate' AS kind, id, name, code FROM administrative_area
             WHERE lower(name) LIKE ? OR lower(coalesce(name_ar, '')) LIKE ?
            UNION ALL
            SELECT 'forest-zone', id, name, governorate FROM forest_zone
             WHERE lower(name) LIKE ? OR lower(governorate) LIKE ?
            UNION ALL
            SELECT 'species', id, common_name, scientific_name FROM species
             WHERE lower(common_name) LIKE ? OR lower(scientific_name) LIKE ?
            ORDER BY name LIMIT 25
            """, (rs, rowNum) -> {
                var result = new LinkedHashMap<String,Object>();
                result.put("kind",rs.getString("kind")); result.put("id",rs.getLong("id"));
                result.put("name",rs.getString("name")); result.put("context",rs.getString("code")); return result;
            },
            like, like, like, like, like, like);
    }

    @GetMapping("/top")
    public List<Map<String, Object>> top(@RequestParam(defaultValue = "biodiversityScore") String metric,
                                         @RequestParam(defaultValue = "10") int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        String column = metricColumn(metric);
        return jdbc.query("""
            SELECT h3_index, governorate, %s AS metric_value, observation_count, source
            FROM hex_cell WHERE resolution = 5 AND %s IS NOT NULL
            ORDER BY %s DESC LIMIT ?
            """.formatted(column, column, column), (rs, rowNum) -> {
                var result = new LinkedHashMap<String,Object>();
                result.put("h3Index",rs.getString("h3_index")); result.put("governorate",rs.getString("governorate"));
                result.put("value",rs.getObject("metric_value")); result.put("observationCount",rs.getInt("observation_count"));
                result.put("source",rs.getString("source")); return result;
            }, limit);
    }

    @GetMapping("/export")
    public ResponseEntity<String> export(@RequestParam(defaultValue = "cell") String level,
                                         @RequestParam(defaultValue = "biodiversityScore") String metric,
                                         @RequestParam(defaultValue = "csv") String format) {
        if (!"cell".equals(level) && !"hex".equals(level)) throw new IllegalArgumentException("level must be cell or hex");
        if (!Set.of("csv", "geojson").contains(format)) throw new IllegalArgumentException("format must be csv or geojson");
        metricColumn(metric);
        var rows = hexes(5, metric, null, null, null, null, "all");
        String body;
        MediaType mediaType;
        if ("geojson".equals(format)) {
            try { body = mapper.writeValueAsString(rows); }
            catch (Exception ex) { throw new IllegalStateException("Could not serialize GeoJSON", ex); }
            mediaType = MediaType.valueOf("application/geo+json");
        } else {
            var out = new StringBuilder("h3Index,governorate,metric,forestCoverPct,biodiversityScore,observationCount,source\n");
            for (Object raw : (List<?>) rows.get("features")) {
                var feature = (Map<?, ?>) raw;
                var p = (Map<?, ?>) feature.get("properties");
                out.append(csv(p.get("h3Index"))).append(',').append(csv(p.get("governorate"))).append(',')
                    .append(csv(metric)).append(',').append(csv(p.get("forestCoverPct"))).append(',')
                    .append(csv(p.get("biodiversityScore"))).append(',').append(csv(p.get("observationCount")))
                    .append(',').append(csv(p.get("source"))).append('\n');
            }
            body = out.toString();
            mediaType = MediaType.TEXT_PLAIN;
        }
        return ResponseEntity.ok().contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("forest-map." + format).build().toString())
            .body(body);
    }

    @GetMapping("/compare/fire")
    public Map<String, Object> compareFire(@RequestParam String cell,
                                           @RequestParam(required = false) String fireDate,
                                           @RequestParam(defaultValue = "30") int windowDays) {
        if (windowDays < 1 || windowDays > 365) throw new IllegalArgumentException("windowDays must be between 1 and 365");
        jdbc.queryForObject("SELECT h3_index FROM hex_cell WHERE h3_index = ?", String.class, cell);
        return Map.of("cell", cell, "fireDate", fireDate == null ? "unknown" : fireDate,
            "windowDays", windowDays, "status", "insufficient data",
            "message", "Fire detections are not available in the demo dataset.",
            "samplingBiasNote", "Observation counts reflect sampling effort, not true abundance.");
    }

    private String csv(Object value) {
        if (value == null) return "";
        String text = String.valueOf(value);
        return text.contains(",") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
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
    properties.put("protectedAreaPct", rs.getObject("protected_area_pct"));
    properties.put("treeCoverLossHa", rs.getObject("tree_cover_loss_ha"));
    properties.put("speciesRichness", rs.getObject("species_richness"));
    properties.put("threatenedSpeciesCount", rs.getObject("threatened_species_count"));
    properties.put("firePressure", rs.getObject("fire_pressure"));
    properties.put("speciesAtRisk", rs.getObject("species_at_risk"));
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
        case "protectedAreaPct" -> "protected_area_pct";
        case "treeCoverLossHa" -> "tree_cover_loss_ha";
        case "speciesRichness" -> "species_richness";
        case "threatenedSpeciesCount" -> "threatened_species_count";
        case "firePressure" -> "fire_pressure";
        case "speciesAtRisk" -> "species_at_risk";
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
