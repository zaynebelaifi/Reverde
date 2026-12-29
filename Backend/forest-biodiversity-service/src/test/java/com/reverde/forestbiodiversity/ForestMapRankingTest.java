package com.reverde.forestbiodiversity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.forestbiodiversity.controller.ForestMapController;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.assertThat;

class ForestMapRankingTest {
    @Test void ranksRealCellsEvenWhenTheirGovernorateHasNotBeenAssigned() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:ranking;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE hex_cell(h3_index VARCHAR, governorate VARCHAR, species_richness DOUBLE, observation_count INT, source VARCHAR, resolution INT)");
        jdbc.update("INSERT INTO hex_cell VALUES ('cell-a',NULL,12,20,'GBIF',5)");
        var result = new ForestMapController(jdbc,new ObjectMapper(),false).top("speciesRichness",10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("governorate")).isNull();
        assertThat(result.get(0).get("value")).isEqualTo(12.0);
    }
}
