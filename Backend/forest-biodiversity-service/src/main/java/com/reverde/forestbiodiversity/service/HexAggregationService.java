package com.reverde.forestbiodiversity.service;

import com.uber.h3core.H3Core;
import com.uber.h3core.util.LatLng;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the precomputed H3 layers from persisted, geocoded occurrences. */
@Service
public class HexAggregationService {
    private final JdbcTemplate jdbc;
    private final H3Core h3;

    public HexAggregationService(JdbcTemplate jdbc) throws IOException {
        this.jdbc = jdbc;
        this.h3 = H3Core.newInstance();
    }

    @Transactional
    public Result aggregate() {
        List<Map<String, Object>> occurrences = jdbc.queryForList("SELECT latitude, longitude, scientific_name FROM species_occurrence");
        int read = occurrences.size(), inserted = 0, updated = 0;
        for (int resolution : new int[] {5, 6}) {
            Map<String, CellStats> cells = new HashMap<>();
            for (Map<String, Object> occurrence : occurrences) {
                String cell = h3.latLngToCellAddress(((Number) occurrence.get("latitude")).doubleValue(), ((Number) occurrence.get("longitude")).doubleValue(), resolution);
                cells.computeIfAbsent(cell, ignored -> new CellStats()).add(String.valueOf(occurrence.get("scientific_name")));
            }
            int maxRichness = cells.values().stream().mapToInt(CellStats::richness).max().orElse(0);
            for (Map.Entry<String, CellStats> entry : cells.entrySet()) {
                String address = entry.getKey(); CellStats stats = entry.getValue();
                LatLng center = h3.cellToLatLng(address);
                String polygon = polygonWkt(h3.cellToBoundary(address));
                String governorate = governorateAt(center);
                Double score = stats.observations < 10 || maxRichness == 0 ? null : (stats.richness() * 100.0 / maxRichness);
                boolean exists = jdbc.queryForObject("SELECT count(*) FROM hex_cell WHERE h3_index = ?", Integer.class, address) > 0;
                jdbc.update("""
                    INSERT INTO hex_cell(h3_index, resolution, centroid, boundary, governorate, forest_cover_pct, biodiversity_score, observation_count, species_richness, source, source_id)
                    VALUES (?, ?, ST_SetSRID(ST_Point(?, ?), 4326), ST_GeomFromText(?, 4326), CAST(? AS VARCHAR), CAST(NULL AS DOUBLE PRECISION), ?, ?, ?, 'GBIF', ?)
                    ON CONFLICT (h3_index) DO UPDATE SET centroid=EXCLUDED.centroid, boundary=EXCLUDED.boundary, governorate=EXCLUDED.governorate, biodiversity_score=EXCLUDED.biodiversity_score, observation_count=EXCLUDED.observation_count, species_richness=EXCLUDED.species_richness, source='GBIF'
                    """, address, resolution, center.lng, center.lat, polygon, governorate, score, stats.observations, stats.richness(), "gbif-h3:" + address);
                if (exists) updated++; else inserted++;
            }
        }
        return new Result(read, inserted, updated);
    }

    private String governorateAt(LatLng center) {
        return jdbc.query("""
            SELECT name FROM administrative_area
            WHERE level='governorate'
              AND ST_Intersects(geometry, ST_SetSRID(ST_Point(?, ?), 4326))
            ORDER BY ST_Area(ST_Intersection(geometry, ST_SetSRID(ST_Point(?, ?), 4326))) DESC
            LIMIT 1
            """, rs -> rs.next() ? rs.getString(1) : null,
            center.lng, center.lat, center.lng, center.lat);
    }

    private String polygonWkt(List<LatLng> boundary) {
        StringBuilder wkt = new StringBuilder("POLYGON((");
        for (LatLng point : boundary) wkt.append(point.lng).append(' ').append(point.lat).append(',');
        LatLng first = boundary.get(0); wkt.append(first.lng).append(' ').append(first.lat).append("))");
        return wkt.toString();
    }

    private static final class CellStats {
        private int observations;
        private final Set<String> species = new HashSet<>();
        void add(String scientificName) { observations++; species.add(scientificName); }
        int richness() { return species.size(); }
    }

    public record Result(int read, int inserted, int updated) { }
}
