package com.reverde.forestbiodiversity.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Imports source geometries and bounded raster samples; never substitutes demo values. */
@Service
public class ForestExternalDataService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Environment environment;
    private final TransactionTemplate transactions;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    public ForestExternalDataService(JdbcTemplate jdbc, ObjectMapper mapper, Environment environment,
            org.springframework.transaction.PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc; this.mapper = mapper; this.environment = environment;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public Result syncProtectedAreas() {
        String query = "[out:json][timeout:90];area[\"ISO3166-1\"=\"TN\"][admin_level=2]->.tn;"
            + "(way[landuse=forest](area.tn);way[natural=wood](area.tn);"
            + "relation[landuse=forest](area.tn);relation[natural=wood](area.tn);"
            + "way[boundary=protected_area](area.tn);relation[boundary=protected_area](area.tn);"
            + "way[leisure=nature_reserve](area.tn);relation[leisure=nature_reserve](area.tn););out geom;";
        String endpoint = environment.getProperty("FOREST_OVERPASS_URL", "https://overpass-api.de/api/interpreter");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(110))
                .header("User-Agent", "ReVerde-Forest/1.0 (local educational GIS importer)")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8))).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IllegalStateException("Overpass returned HTTP " + response.statusCode());
            JsonNode data = mapper.readTree(response.body());
            if (data.has("remark")) throw new IllegalStateException("Overpass did not return a complete result: " + data.get("remark").asText());
            if (!data.path("elements").isArray()) throw new IllegalStateException("Overpass response has no elements array");
            List<Landscape> landscapes = new ArrayList<>();
            for (JsonNode element : data.path("elements")) {
                List<List<List<Double>>> lines = new ArrayList<>();
                if ("way".equals(element.path("type").asText())) addLine(element.path("geometry"), lines);
                else for (JsonNode member : element.path("members")) {
                    if ("way".equals(member.path("type").asText())
                        && List.of("", "outer", "inner").contains(member.path("role").asText())) addLine(member.path("geometry"), lines);
                }
                if (lines.isEmpty()) continue;
                JsonNode tags = element.path("tags");
                String kind = "protected_area".equals(tags.path("boundary").asText())
                    || "nature_reserve".equals(tags.path("leisure").asText()) ? "protected" : "forest";
                String name = tags.path("name:en").asText(tags.path("name").asText("Unnamed " + kind));
                landscapes.add(new Landscape(element.path("type").asText() + "/" + element.path("id").asText(),
                    name.substring(0, Math.min(name.length(), 500)), kind,
                    mapper.writeValueAsString(Map.of("type", "MultiLineString", "coordinates", lines))));
            }
            if (landscapes.isEmpty()) throw new IllegalStateException("Overpass returned no polygon candidates; previous data retained");
            return transactions.execute(status -> {
                int inserted = 0, updated = 0;
                for (Landscape landscape : landscapes) {
                    boolean exists = jdbc.queryForObject("SELECT count(*) FROM osm_landscape WHERE source_id=?", Integer.class, landscape.id()) > 0;
                    int written = jdbc.update("""
                        WITH shape AS (SELECT ST_Multi(ST_CollectionExtract(ST_MakeValid(
                          ST_BuildArea(ST_SetSRID(ST_GeomFromGeoJSON(?),4326))),3)) AS geom)
                        INSERT INTO osm_landscape(source_id,name,kind,geometry)
                        SELECT ?,?,?,geom FROM shape WHERE NOT ST_IsEmpty(geom)
                        ON CONFLICT(source_id) DO UPDATE SET name=EXCLUDED.name, kind=EXCLUDED.kind,
                          geometry=EXCLUDED.geometry, imported_at=CURRENT_TIMESTAMP
                        """, landscape.geometry(), landscape.id(), landscape.name(), landscape.kind());
                    if (written > 0) { if (exists) updated++; else inserted++; }
                }
                if (inserted + updated == 0) throw new IllegalStateException("No valid OSM polygon was imported");
                jdbc.update("""
                    UPDATE hex_cell h SET protected_area_pct=LEAST(100.0, COALESCE((
                      SELECT 100.0 * ST_Area(ST_CollectionExtract(ST_UnaryUnion(ST_Collect(ST_Intersection(h.boundary,o.geometry))),3)::geography)
                        / NULLIF(ST_Area(h.boundary::geography),0)
                      FROM osm_landscape o WHERE o.kind='protected' AND o.geometry && h.boundary
                        AND ST_Intersects(o.geometry,h.boundary)),0)),
                      metric_metadata=metric_metadata || jsonb_build_object('protectedAreaPct',
                        jsonb_build_object('dataset','OpenStreetMap','method','polygon intersection; mapped coverage, not official designation',
                          'license','ODbL 1.0','importedAt',CURRENT_TIMESTAMP))
                    """);
                freshness("OpenStreetMap");
                return new Result(landscapes.size(), inserted, updated);
            });
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); throw new IllegalStateException("Overpass import interrupted");
        } catch (Exception error) {
            throw new IllegalStateException("OSM import failed: " + error.getMessage(), error);
        }
    }

    private void addLine(JsonNode geometry, List<List<List<Double>>> lines) {
        List<List<Double>> points = new ArrayList<>();
        for (JsonNode point : geometry) {
            if (point.has("lon") && point.has("lat")) points.add(List.of(point.get("lon").asDouble(), point.get("lat").asDouble()));
        }
        if (points.size() >= 2) lines.add(points);
    }

    public Result syncRaster(String job) {
        List<Map<String, Object>> cells = jdbc.query("""
            SELECT h3_index, ST_AsGeoJSON(boundary) AS geometry, ST_Area(boundary::geography)/10000 AS area_ha
            FROM hex_cell ORDER BY resolution,h3_index
            """, (rs, n) -> {
                try { return Map.of("h3Index", rs.getString("h3_index"), "geometry",
                    mapper.readTree(rs.getString("geometry")), "areaHa", rs.getDouble("area_ha")); }
                catch (Exception error) { throw new IllegalStateException("Invalid cell geometry", error); }
            });
        if (cells.isEmpty()) throw new IllegalArgumentException("Run species-occurrences-sync and hex-aggregation before importing raster metrics");
        Path output = null, errors = null;
        Process process = null;
        try {
            output = Files.createTempFile("reverde-raster-", ".json");
            errors = Files.createTempFile("reverde-raster-", ".log");
            String python = environment.getProperty("FOREST_RASTER_PYTHON", "python");
            String script = environment.getProperty("FOREST_RASTER_SCRIPT", "ingestion/raster_metrics.py");
            process = new ProcessBuilder(python, script).redirectOutput(output.toFile()).redirectError(errors.toFile()).start();
            try (var input = process.getOutputStream()) {
                mapper.writeValue(input, Map.of("job", job, "cells", cells,
                    "sampleSize", environment.getProperty("FOREST_RASTER_SAMPLE_SIZE", Integer.class, 128)));
            }
            if (!process.waitFor(15, TimeUnit.MINUTES)) {
                process.destroyForcibly(); throw new IllegalStateException("Raster sampling exceeded 15 minutes; previous metrics retained");
            }
            if (process.exitValue() != 0) {
                String detail = Files.readString(errors);
                throw new IllegalStateException(detail.substring(Math.max(0, detail.length()-1200)));
            }
            JsonNode result = mapper.readTree(output.toFile());
            if (!result.path("rows").isArray() || result.path("rows").size() != cells.size())
                throw new IllegalStateException("Raster worker returned an incomplete result; previous metrics retained");
            return transactions.execute(status -> {
                int updated = 0;
                for (JsonNode row : result.path("rows")) {
                    JsonNode values = row.path("metrics");
                    String metadata;
                    try { metadata = mapper.writeValueAsString(Map.of(
                        "tree-cover-loss-sync".equals(job) ? "treeCoverLossHa" : "forestCoverPct", row.path("metadata"))); }
                    catch (Exception error) { throw new IllegalStateException(error); }
                    if ("tree-cover-loss-sync".equals(job)) {
                        updated += jdbc.update("UPDATE hex_cell SET tree_cover_loss_ha=?, metric_metadata=metric_metadata || CAST(? AS jsonb) WHERE h3_index=?",
                            values.path("treeCoverLossHa").asDouble(), metadata, row.path("h3Index").asText());
                    } else {
                        updated += jdbc.update("""
                            UPDATE hex_cell SET forest_cover_pct=?,tree_cover_pct=?,shrubland_pct=?,grassland_pct=?,cropland_pct=?,built_up_pct=?,
                              metric_metadata=metric_metadata || CAST(? AS jsonb) WHERE h3_index=?
                            """, values.path("forestCoverPct").asDouble(),values.path("treeCoverPct").asDouble(),
                            values.path("shrublandPct").asDouble(),values.path("grasslandPct").asDouble(),
                            values.path("croplandPct").asDouble(),values.path("builtUpPct").asDouble(),metadata,row.path("h3Index").asText());
                    }
                }
                freshness("tree-cover-loss-sync".equals(job) ? "Hansen Global Forest Change" : "ESA WorldCover");
                return new Result(result.path("read").asInt(),0,updated);
            });
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); throw new IllegalStateException("Raster import interrupted");
        } catch (Exception error) {
            throw new IllegalStateException("Raster import failed: " + error.getMessage(),error);
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            try { if (output != null) Files.deleteIfExists(output); if (errors != null) Files.deleteIfExists(errors); }
            catch (Exception ignored) { }
        }
    }

    private void freshness(String source) { jdbc.update("UPDATE data_source SET last_success=CURRENT_TIMESTAMP WHERE name=?",source); }
    public record Result(int read, int inserted, int updated) { }
    private record Landscape(String id, String name, String kind, String geometry) { }
}
