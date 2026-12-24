package com.reverde.forestbiodiversity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ForestIngestionJobService {
    private static final Logger log = LoggerFactory.getLogger(ForestIngestionJobService.class);
    private static final List<String> JOBS = List.of("boundaries-sync", "forests-protected-sync", "land-cover-sync",
        "tree-cover-loss-sync", "species-occurrences-sync", "fire-hotspots-sync", "hex-aggregation");
    private final JdbcTemplate jdbc;
    private final Environment environment;
    private final ObjectMapper mapper;
    private final HexAggregationService hexAggregation;
    private final RestClient gbif = RestClient.builder().baseUrl("https://api.gbif.org/v1").build();
    private final boolean demo;

    public ForestIngestionJobService(JdbcTemplate jdbc, Environment environment, ObjectMapper mapper,
                                     HexAggregationService hexAggregation,
                                     @Value("${forest.map.demo:false}") boolean demo) {
        this.jdbc = jdbc; this.environment = environment; this.mapper = mapper;
        this.hexAggregation = hexAggregation; this.demo = demo;
    }

    public List<String> jobs() { return JOBS; }

    public void run(String job) {
        if (!JOBS.contains(job)) throw new IllegalArgumentException("unknown ingestion job: " + job);
        execute(job, () -> {
            if (!enabled(job)) return new Counts(0, 0, 0, "SKIPPED", "Job disabled by configuration");
            return switch (job) {
                case "boundaries-sync" -> syncBoundaries();
                case "species-occurrences-sync" -> syncGbifOccurrences();
                case "forests-protected-sync" -> skipped("OSM Overpass adapter requires the production profile");
                case "land-cover-sync" -> skipped("ESA WorldCover raster adapter requires the production profile");
                case "tree-cover-loss-sync" -> skipped("GFW API key is not configured");
                case "fire-hotspots-sync" -> skipped("FIRMS_MAP_KEY is not configured");
                case "hex-aggregation" -> {
                    if (demo) yield skipped("H3 aggregation is disabled in demo mode");
                    HexAggregationService.Result result = hexAggregation.aggregate();
                    yield new Counts(result.read(), result.inserted(), result.updated(), "SUCCESS", null);
                }
                default -> skipped("No adapter configured");
            };
        });
    }

    @Scheduled(cron = "${forest.jobs.boundaries-sync}", zone = "${forest.jobs.zone}") public void boundariesSync() { run("boundaries-sync"); }
    @Scheduled(cron = "${forest.jobs.forests-protected-sync}", zone = "${forest.jobs.zone}") public void forestsProtectedSync() { run("forests-protected-sync"); }
    @Scheduled(cron = "${forest.jobs.land-cover-sync}", zone = "${forest.jobs.zone}") public void landCoverSync() { run("land-cover-sync"); }
    @Scheduled(cron = "${forest.jobs.tree-cover-loss-sync}", zone = "${forest.jobs.zone}") public void treeCoverLossSync() { run("tree-cover-loss-sync"); }
    @Scheduled(cron = "${forest.jobs.species-occurrences-sync}", zone = "${forest.jobs.zone}") public void speciesOccurrencesSync() { run("species-occurrences-sync"); }
    @Scheduled(cron = "${forest.jobs.fire-hotspots-sync}", zone = "${forest.jobs.zone}") public void fireHotspotsSync() { run("fire-hotspots-sync"); }
    @Scheduled(cron = "${forest.jobs.hex-aggregation}", zone = "${forest.jobs.zone}") public void hexAggregation() { run("hex-aggregation"); }

    private boolean enabled(String job) {
        return environment.getProperty("FOREST_JOB_" + job.toUpperCase().replace('-', '_') + "_ENABLED", Boolean.class, false);
    }

    private Counts syncBoundaries() {
        if (demo) return skipped("Boundary persistence is disabled in demo mode; API serves the verified dataset");
        try (InputStream stream = getClass().getResourceAsStream("/data/tunisia-governorates.geojson")) {
            if (stream == null) throw new IllegalStateException("Boundary dataset is missing");
            Map<?, ?> data = mapper.readValue(stream, Map.class);
            int read = 0, inserted = 0, updated = 0;
            Object rawFeatures = data.get("features");
            if (rawFeatures instanceof List<?> features) for (Object raw : features) {
                if (!(raw instanceof Map<?, ?> feature)) continue;
                Map<?, ?> props = (Map<?, ?>) feature.get("properties");
                String sourceId = "riatelab:" + props.get("gouv_id");
                String code = String.valueOf(props.get("gouv_id"));
                String name = String.valueOf(props.get("gouv_fr"));
                String geometry = mapper.writeValueAsString(feature.get("geometry"));
                boolean exists = jdbc.queryForObject("SELECT count(*) FROM administrative_area WHERE source = ? AND source_id = ?", Integer.class, "RIATELAB", sourceId) > 0;
                jdbc.update("""
                    INSERT INTO administrative_area(level, code, name, name_ar, source, source_id, geometry)
                    VALUES ('governorate', ?, ?, ?, 'RIATELAB', ?, ST_Multi(ST_SetSRID(ST_GeomFromGeoJSON(?), 4326)))
                    ON CONFLICT (source, source_id) DO UPDATE SET code=EXCLUDED.code, name=EXCLUDED.name, name_ar=EXCLUDED.name_ar, geometry=EXCLUDED.geometry
                    """, code, name, props.get("gouv_ar"), sourceId, geometry);
                read++; if (exists) updated++; else inserted++;
            }
            return new Counts(read, inserted, updated, "SUCCESS", null);
        } catch (Exception ex) { throw new IllegalStateException("Boundary sync failed: " + ex.getMessage(), ex); }
    }

    private Counts syncGbifOccurrences() {
        int limit = environment.getProperty("FOREST_GBIF_PAGE_SIZE", Integer.class, 100);
        int offset = 0, read = 0, inserted = 0, updated = 0;
        while (offset < environment.getProperty("FOREST_GBIF_MAX_ROWS", Integer.class, 500)) {
            int pageOffset = offset;
            Map<?, ?> response = gbif.get().uri(uri -> uri.path("/occurrence/search").queryParam("country", "TN")
                .queryParam("hasCoordinate", "true").queryParam("hasGeospatialIssue", "false")
                .queryParam("limit", limit).queryParam("offset", pageOffset).build()).retrieve().body(Map.class);
            if (response == null || !(response.get("results") instanceof List<?> page) || page.isEmpty()) break;
            for (Object raw : page) {
                if (!(raw instanceof Map<?, ?> item) || item.get("key") == null || item.get("scientificName") == null
                    || item.get("decimalLatitude") == null || item.get("decimalLongitude") == null) continue;
                String sourceId = String.valueOf(item.get("key"));
                String scientific = String.valueOf(item.get("scientificName"));
                String common = item.get("vernacularName") == null ? null : String.valueOf(item.get("vernacularName"));
                double lat = ((Number) item.get("decimalLatitude")).doubleValue();
                double lon = ((Number) item.get("decimalLongitude")).doubleValue();
                String license = item.get("license") == null ? null : String.valueOf(item.get("license"));
                boolean exists = jdbc.queryForObject("SELECT count(*) FROM species_occurrence WHERE source='GBIF' AND source_id=?", Integer.class, sourceId) > 0;
                jdbc.update("""
                    INSERT INTO species_occurrence(source, source_id, species_key, scientific_name, common_name, latitude, longitude, observed_at, license)
                    VALUES ('GBIF', ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (source, source_id) DO UPDATE SET scientific_name=EXCLUDED.scientific_name, common_name=EXCLUDED.common_name, latitude=EXCLUDED.latitude, longitude=EXCLUDED.longitude, observed_at=EXCLUDED.observed_at, license=EXCLUDED.license
                    """, sourceId, item.get("speciesKey"), scientific, common, lat, lon, occurrenceTime(item), license);
                jdbc.update("""
                    INSERT INTO species(common_name, scientific_name, type, source, source_id, license)
                    VALUES (?, ?, 'Unknown', 'GBIF', ?, ?)
                    ON CONFLICT DO NOTHING
                    """, common == null ? scientific : common, scientific, "species:" + (item.get("speciesKey") == null ? sourceId : item.get("speciesKey")), license);
                jdbc.update("""
                    UPDATE species SET common_name=COALESCE(?, common_name), source='GBIF', license=COALESCE(?, license)
                    WHERE scientific_name=? AND source='GBIF'
                    """, common, license, scientific);
                read++; if (exists) updated++; else inserted++;
            }
            offset += page.size();
            if (page.size() < limit) break;
        }
        return new Counts(read, inserted, updated, "SUCCESS", null);
    }

    private Timestamp occurrenceTime(Map<?, ?> item) {
        Object event = item.get("eventDate");
        if (event == null) return null;
        try { return Timestamp.from(OffsetDateTime.parse(String.valueOf(event)).toInstant()); }
        catch (RuntimeException ignored) { try { return Timestamp.valueOf(String.valueOf(event).substring(0, 10) + " 00:00:00"); } catch (RuntimeException ignoredAgain) { return null; } }
    }

    private Counts skipped(String reason) { log.warn("Forest ingestion skipped: {}", reason); return new Counts(0, 0, 0, "SKIPPED", reason); }

    private void execute(String job, Supplier<Counts> operation) {
        var started = OffsetDateTime.now();
        try {
            var result = operation.get();
            jdbc.update("INSERT INTO ingestion_job_run(job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", job, started, OffsetDateTime.now(), result.status(), result.read(), result.inserted(), result.updated(), result.error());
        } catch (RuntimeException ex) {
            log.error("Ingestion job {} failed", job, ex);
            jdbc.update("INSERT INTO ingestion_job_run(job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error) VALUES (?, ?, ?, 'FAILED', 0, 0, 0, ?)", job, started, OffsetDateTime.now(), ex.getMessage());
        }
    }

    public List<Map<String, Object>> latestRuns() {
        return jdbc.queryForList("SELECT DISTINCT ON (job) job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error FROM ingestion_job_run ORDER BY job, started_at DESC");
    }
    private record Counts(int read, int inserted, int updated, String status, String error) { }
}
