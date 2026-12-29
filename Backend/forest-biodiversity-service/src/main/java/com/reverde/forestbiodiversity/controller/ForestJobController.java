package com.reverde.forestbiodiversity.controller;

import com.reverde.forestbiodiversity.service.ForestIngestionJobService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/forest/admin/jobs")
public class ForestJobController {
    private final ForestIngestionJobService jobs;

    public ForestJobController(ForestIngestionJobService jobs) { this.jobs = jobs; }

    @GetMapping
    public Map<String, Object> list() {
        return Map.of("jobs", jobs.jobs(), "jobDetails", jobs.details(), "latestRuns", jobs.latestRuns());
    }

    @PostMapping("/{job}/run")
    public ResponseEntity<Map<String, Object>> run(@PathVariable String job) {
        jobs.run(job);
        var response = new LinkedHashMap<String, Object>();
        response.put("job", job);
        response.put("status", "accepted");
        response.put("message", "Job executed; inspect latestRuns for its recorded result.");
        return ResponseEntity.accepted().body(response);
    }
}
