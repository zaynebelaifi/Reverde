package com.reverde.forestbiodiversity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.forestbiodiversity.service.*;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ForestJobRecoveryTest {
    @Test void startupRecoveryDoesNotFailJobsAcceptedDuringStartup() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:recovery-jobs;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE ingestion_job_run(job VARCHAR,status VARCHAR,started_at TIMESTAMP WITH TIME ZONE,finished_at TIMESTAMP WITH TIME ZONE,error VARCHAR)");
        jdbc.update("INSERT INTO ingestion_job_run(job,status,started_at) VALUES ('old','RUNNING',?)",OffsetDateTime.now().minusHours(1));
        var service = new ForestIngestionJobService(jdbc,new MockEnvironment(),new ObjectMapper(),
            mock(HexAggregationService.class),mock(ForestExternalDataService.class),false);
        try {
            jdbc.update("INSERT INTO ingestion_job_run(job,status,started_at) VALUES ('new','QUEUED',?)",OffsetDateTime.now().plusSeconds(1));
            service.recoverInterruptedRuns();
            assertThat(jdbc.queryForObject("SELECT status FROM ingestion_job_run WHERE job='old'",String.class)).isEqualTo("FAILED");
            assertThat(jdbc.queryForObject("SELECT status FROM ingestion_job_run WHERE job='new'",String.class)).isEqualTo("QUEUED");
        } finally { service.stop(); }
    }
}
