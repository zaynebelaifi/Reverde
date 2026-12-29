package com.reverde.forestbiodiversity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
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
    private final java.util.Set<String> active = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final OffsetDateTime bootStartedAt = OffsetDateTime.now();
    private final java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final ForestExternalDataService externalData;
    private final JdbcTemplate jdbc;
    private final Environment environment;
    private final ObjectMapper mapper;
    private final HexAggregationService hexAggregation;
    private final RestClient gbif = RestClient.builder().baseUrl("https://api.gbif.org/v1").requestFactory(httpTimeouts()).build();
    private final RestClient firms = RestClient.builder().baseUrl("https://firms.modaps.eosdis.nasa.gov").requestFactory(httpTimeouts()).build();
    private final boolean demo;

    public ForestIngestionJobService(JdbcTemplate jdbc, Environment environment, ObjectMapper mapper,
                                     HexAggregationService hexAggregation, ForestExternalDataService externalData,
                                     @Value("${forest.map.demo:false}") boolean demo) {
        this.jdbc = jdbc; this.environment = environment; this.mapper = mapper;
        this.hexAggregation = hexAggregation; this.externalData = externalData; this.demo = demo;
    }

    private static org.springframework.http.client.SimpleClientHttpRequestFactory httpTimeouts() {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000); factory.setReadTimeout(45000); return factory;
    }

    public List<String> jobs() { return JOBS; }

    public void run(String job) {
        run(job, true);
    }

    private void run(String job, boolean manual) {
        if (!JOBS.contains(job)) throw new IllegalArgumentException("unknown ingestion job: " + job);
        if (!active.add(job)) {
            if (manual) throw new com.reverde.forestbiodiversity.exception.DomainConflictException("This job is already queued or running.");
            return;
        }
        Long runId;
        try {
            runId = jdbc.queryForObject("INSERT INTO ingestion_job_run(job, started_at, status) VALUES (?, CURRENT_TIMESTAMP, 'QUEUED') RETURNING id", Long.class, job);
        } catch (RuntimeException error) { active.remove(job); throw error; }
        executor.submit(() -> execute(job, runId, () -> {
            if (!manual && !enabled(job)) return new Counts(0, 0, 0, "SKIPPED", "Job disabled by configuration");
            return switch (job) {
                case "boundaries-sync" -> syncBoundaries();
                case "species-occurrences-sync" -> syncGbifOccurrences();
                case "forests-protected-sync" -> counts(externalData.syncProtectedAreas());
                case "land-cover-sync", "tree-cover-loss-sync" -> counts(externalData.syncRaster(job));
                case "fire-hotspots-sync" -> syncFireHotspots();
                case "hex-aggregation" -> {
                    if (demo) yield skipped("H3 aggregation is disabled in demo mode");
                    HexAggregationService.Result result = hexAggregation.aggregate();
                    yield new Counts(result.read(), result.inserted(), result.updated(), "SUCCESS", null);
                }
                default -> skipped("No adapter configured");
            };
        }));
    }

    private Counts counts(ForestExternalDataService.Result result) {
        return new Counts(result.read(), result.inserted(), result.updated(), "SUCCESS", null);
    }

    @jakarta.annotation.PreDestroy
    public void stop() { executor.shutdownNow(); }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void recoverInterruptedRuns() {
        if (!environment.getProperty("spring.flyway.enabled", Boolean.class, true)) return;
        jdbc.update("UPDATE ingestion_job_run SET status='FAILED', finished_at=CURRENT_TIMESTAMP, error='Service restarted before this job completed; run it again' WHERE status IN ('RUNNING','QUEUED') AND started_at < ?", bootStartedAt);
    }

    @Scheduled(cron = "${forest.jobs.boundaries-sync}", zone = "${forest.jobs.zone}") public void boundariesSync() { run("boundaries-sync", false); }
    @Scheduled(cron = "${forest.jobs.forests-protected-sync}", zone = "${forest.jobs.zone}") public void forestsProtectedSync() { run("forests-protected-sync", false); }
    @Scheduled(cron = "${forest.jobs.land-cover-sync}", zone = "${forest.jobs.zone}") public void landCoverSync() { run("land-cover-sync", false); }
    @Scheduled(cron = "${forest.jobs.tree-cover-loss-sync}", zone = "${forest.jobs.zone}") public void treeCoverLossSync() { run("tree-cover-loss-sync", false); }
    @Scheduled(cron = "${forest.jobs.species-occurrences-sync}", zone = "${forest.jobs.zone}") public void speciesOccurrencesSync() { run("species-occurrences-sync", false); }
    @Scheduled(cron = "${forest.jobs.fire-hotspots-sync}", zone = "${forest.jobs.zone}") public void fireHotspotsSync() { run("fire-hotspots-sync", false); }
    @Scheduled(cron = "${forest.jobs.hex-aggregation}", zone = "${forest.jobs.zone}") public void hexAggregation() { run("hex-aggregation", false); }

    private boolean enabled(String job) {
        boolean defaultEnabled = "species-occurrences-sync".equals(job);
        return environment.getProperty("FOREST_JOB_" + job.toUpperCase().replace('-', '_') + "_ENABLED",
            Boolean.class, defaultEnabled);
    }

    public List<Map<String, Object>> details() {
        var details = new ArrayList<Map<String, Object>>();
        for (String job : JOBS) {
            var detail = new LinkedHashMap<String, Object>();
            detail.put("name", job);
            detail.put("schedule", environment.getProperty("forest.jobs." + job, "not configured"));
            detail.put("enabled", enabled(job));
            detail.put("running", active.contains(job));
            boolean raster = job.equals("land-cover-sync") || job.equals("tree-cover-loss-sync");
            boolean ready = (!raster || environment.containsProperty("FOREST_RASTER_PYTHON"))
                && (!job.equals("fire-hotspots-sync") || !environment.getProperty("FIRMS_MAP_KEY", "").isBlank());
            detail.put("available", ready);
            detail.put("message", ready ? "" : raster ? "Install and configure the local raster importer first." : "Add a NASA FIRMS key to enable this feed.");
            details.add(detail);
        }
        return details;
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
            jdbc.update("UPDATE data_source SET last_success=CURRENT_TIMESTAMP WHERE name='Riate Lab'");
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
        jdbc.update("UPDATE data_source SET last_success=CURRENT_TIMESTAMP WHERE name='GBIF'");
        return new Counts(read, inserted, updated, "SUCCESS", null);
    }

    private Counts syncFireHotspots() {
        String key = environment.getProperty("FIRMS_MAP_KEY");
        if (key == null || key.isBlank()) return skipped("FIRMS_MAP_KEY is not configured");
        int days = environment.getProperty("FOREST_FIRMS_DAYS", Integer.class, 2);
        if (days < 1 || days > 10) throw new IllegalArgumentException("FOREST_FIRMS_DAYS must be between 1 and 10");
        String response = firms.get()
            .uri("/api/area/csv/{key}/VIIRS_NOAA20_NRT/7.5,30.2,11.6,37.6/{days}",
                key, days)
            .retrieve().body(String.class);
        if (response == null || response.isBlank()) return skipped("NASA FIRMS returned no CSV data");
        String[] lines = response.split("\\R");
        if (lines.length < 2) {
            if (!lines[0].startsWith("latitude,")) throw new IllegalStateException("NASA FIRMS did not return a valid detection feed");
            jdbc.update("UPDATE data_source SET last_success=CURRENT_TIMESTAMP WHERE name='NASA FIRMS'");
            return new Counts(0, 0, 0, "SUCCESS", null);
        }
        String[] headers = lines[0].split(",", -1);
        Map<String, Integer> columns = new LinkedHashMap<>();
        for (int i = 0; i < headers.length; i++) columns.put(headers[i].trim().toLowerCase(), i);
        int read = 0, inserted = 0, updated = 0;
        for (int row = 1; row < lines.length; row++) {
            if (lines[row].isBlank()) continue;
            String[] values = lines[row].split(",", -1);
            String sourceId = firmsSourceId(columns, values);
            if (sourceId == null) continue;
            double latitude = firmsDouble(columns, values, "latitude");
            double longitude = firmsDouble(columns, values, "longitude");
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) continue;
            OffsetDateTime detectedAt = firmsDetectedAt(columns, values);
            if (detectedAt == null) continue;
            boolean exists = jdbc.queryForObject(
                "SELECT count(*) FROM fire_hotspot WHERE source='NASA FIRMS' AND source_id=?",
                Integer.class, sourceId) > 0;
            jdbc.update("""
                INSERT INTO fire_hotspot(source, source_id, detected_at, latitude, longitude,
                                         confidence, satellite, brightness, frp, day_night)
                VALUES ('NASA FIRMS', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (source, source_id) DO UPDATE SET
                    detected_at=EXCLUDED.detected_at, latitude=EXCLUDED.latitude,
                    longitude=EXCLUDED.longitude, confidence=EXCLUDED.confidence,
                    satellite=EXCLUDED.satellite, brightness=EXCLUDED.brightness,
                    frp=EXCLUDED.frp, day_night=EXCLUDED.day_night
                """, sourceId, detectedAt, latitude, longitude,
                firmsText(columns, values, "confidence"),
                firmsText(columns, values, "satellite"),
                firmsNullableDouble(columns, values, "bright_ti4"),
                firmsNullableDouble(columns, values, "frp"),
                firmsText(columns, values, "daynight"));
            read++;
            if (exists) updated++; else inserted++;
        }
        jdbc.update("UPDATE data_source SET last_success=CURRENT_TIMESTAMP WHERE name='NASA FIRMS'");
        return new Counts(read, inserted, updated, "SUCCESS", null);
    }

    private String firmsSourceId(Map<String, Integer> columns, String[] values) {
        String date = firmsText(columns, values, "acq_date");
        String time = firmsText(columns, values, "acq_time");
        String latitude = firmsText(columns, values, "latitude");
        String longitude = firmsText(columns, values, "longitude");
        if (date == null || time == null || latitude == null || longitude == null) return null;
        return "VIIRS_NOAA20_NRT:" + date + ":" + time + ":" + latitude + ":" + longitude;
    }

    private OffsetDateTime firmsDetectedAt(Map<String, Integer> columns, String[] values) {
        String date = firmsText(columns, values, "acq_date");
        String time = firmsText(columns, values, "acq_time");
        if (date == null || time == null || time.length() != 4) return null;
        try {
            LocalDate day = LocalDate.parse(date);
            LocalTime clock = LocalTime.of(Integer.parseInt(time.substring(0, 2)),
                Integer.parseInt(time.substring(2)));
            return OffsetDateTime.of(day, clock, ZoneOffset.UTC);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String firmsText(Map<String, Integer> columns, String[] values, String name) {
        Integer index = columns.get(name);
        if (index == null || index >= values.length) return null;
        String value = values[index].trim();
        return value.isEmpty() ? null : value;
    }

    private double firmsDouble(Map<String, Integer> columns, String[] values, String name) {
        String value = firmsText(columns, values, name);
        if (value == null) return Double.NaN;
        try { return Double.parseDouble(value); } catch (RuntimeException ignored) { return Double.NaN; }
    }

    private Double firmsNullableDouble(Map<String, Integer> columns, String[] values, String name) {
        double value = firmsDouble(columns, values, name);
        return Double.isFinite(value) ? value : null;
    }

    private Timestamp occurrenceTime(Map<?, ?> item) {
        Object event = item.get("eventDate");
        if (event == null) return null;
        try { return Timestamp.from(OffsetDateTime.parse(String.valueOf(event)).toInstant()); }
        catch (RuntimeException ignored) { try { return Timestamp.valueOf(String.valueOf(event).substring(0, 10) + " 00:00:00"); } catch (RuntimeException ignoredAgain) { return null; } }
    }

    private Counts skipped(String reason) { log.warn("Forest ingestion skipped: {}", reason); return new Counts(0, 0, 0, "SKIPPED", reason); }

    private void execute(String job, Long runId, Supplier<Counts> operation) {
        try {
            jdbc.update("UPDATE ingestion_job_run SET status='RUNNING', started_at=CURRENT_TIMESTAMP WHERE id=?", runId);
            var result = operation.get();
            jdbc.update("UPDATE ingestion_job_run SET finished_at=CURRENT_TIMESTAMP,status=?,rows_read=?,rows_inserted=?,rows_updated=?,error=? WHERE id=?", result.status(),result.read(),result.inserted(),result.updated(),result.error(),runId);
        } catch (RuntimeException ex) {
            String message = ex.getMessage() == null ? "Import failed" : ex.getMessage();
            String firmsKey = environment.getProperty("FIRMS_MAP_KEY", "");
            if (!firmsKey.isBlank()) message = message.replace(firmsKey, "<redacted>");
            log.error("Ingestion job {} failed: {}", job, message);
            jdbc.update("UPDATE ingestion_job_run SET finished_at=CURRENT_TIMESTAMP,status='FAILED',error=? WHERE id=?",message,runId);
        } finally { active.remove(job); }
    }

    public List<Map<String, Object>> latestRuns() {
        return jdbc.queryForList("SELECT DISTINCT ON (job) job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error FROM ingestion_job_run ORDER BY job, started_at DESC");
    }
    private record Counts(int read, int inserted, int updated, String status, String error) { }
}
