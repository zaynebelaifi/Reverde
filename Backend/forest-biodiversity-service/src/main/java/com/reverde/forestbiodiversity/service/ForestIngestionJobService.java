package com.reverde.forestbiodiversity.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ForestIngestionJobService {
    private static final Logger log = LoggerFactory.getLogger(ForestIngestionJobService.class);
    private static final List<String> JOBS = List.of("boundaries-sync", "forests-protected-sync", "land-cover-sync",
        "tree-cover-loss-sync", "species-occurrences-sync", "fire-hotspots-sync", "hex-aggregation");

    private final JdbcTemplate jdbc;
    private final Environment environment;

    public ForestIngestionJobService(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.environment = environment;
    }

    public List<String> jobs() { return JOBS; }

    public void run(String job) {
        if (!JOBS.contains(job)) throw new IllegalArgumentException("unknown ingestion job: " + job);
        execute(job, () -> {
            var enabled = environment.getProperty("FOREST_JOB_" + job.toUpperCase().replace('-', '_') + "_ENABLED", Boolean.class, false);
            if (!enabled) {
                log.warn("Ingestion job {} skipped: external ingestion is not configured", job);
                return new Counts(0, 0, 0, "SKIPPED", "External ingestion is not configured");
            }
            return new Counts(0, 0, 0, "SKIPPED", "Job adapter is not implemented yet");
        });
    }

    @Scheduled(cron = "${forest.jobs.boundaries-sync}", zone = "${forest.jobs.zone}")
    public void boundariesSync() { run("boundaries-sync"); }
    @Scheduled(cron = "${forest.jobs.forests-protected-sync}", zone = "${forest.jobs.zone}")
    public void forestsProtectedSync() { run("forests-protected-sync"); }
    @Scheduled(cron = "${forest.jobs.land-cover-sync}", zone = "${forest.jobs.zone}")
    public void landCoverSync() { run("land-cover-sync"); }
    @Scheduled(cron = "${forest.jobs.tree-cover-loss-sync}", zone = "${forest.jobs.zone}")
    public void treeCoverLossSync() { run("tree-cover-loss-sync"); }
    @Scheduled(cron = "${forest.jobs.species-occurrences-sync}", zone = "${forest.jobs.zone}")
    public void speciesOccurrencesSync() { run("species-occurrences-sync"); }
    @Scheduled(cron = "${forest.jobs.fire-hotspots-sync}", zone = "${forest.jobs.zone}")
    public void fireHotspotsSync() { run("fire-hotspots-sync"); }
    @Scheduled(cron = "${forest.jobs.hex-aggregation}", zone = "${forest.jobs.zone}")
    public void hexAggregation() { run("hex-aggregation"); }

    private void execute(String job, Supplier<Counts> operation) {
        var started = OffsetDateTime.now();
        try {
            var result = operation.get();
            jdbc.update("""
                INSERT INTO ingestion_job_run(job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, job, started, OffsetDateTime.now(), result.status(), result.read(), result.inserted(), result.updated(), result.error());
        } catch (RuntimeException ex) {
            log.error("Ingestion job {} failed", job, ex);
            jdbc.update("""
                INSERT INTO ingestion_job_run(job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error)
                VALUES (?, ?, ?, 'FAILED', 0, 0, 0, ?)
                """, job, started, OffsetDateTime.now(), ex.getMessage());
        }
    }

    public List<Map<String, Object>> latestRuns() {
        return jdbc.queryForList("""
            SELECT DISTINCT ON (job) job, started_at, finished_at, status, rows_read, rows_inserted, rows_updated, error
            FROM ingestion_job_run ORDER BY job, started_at DESC
            """);
    }

    private record Counts(int read, int inserted, int updated, String status, String error) { }
}
