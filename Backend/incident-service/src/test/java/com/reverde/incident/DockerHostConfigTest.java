package com.reverde.incident;

import static org.assertj.core.api.Assertions.assertThat;

import com.reverde.incident.config.DockerHostConfig;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;

class DockerHostConfigTest {
    @Test void onlyLocalAddressesAreReplacedInDocker() {
        var local = new DefaultServiceInstance("a", "forest-biodiversity-service", "localhost", 8081, false);
        var remote = new DefaultServiceInstance("b", "forest-biodiversity-service", "forest.example", 8081, false);
        assertThat(DockerHostConfig.reachable(local, "host.docker.internal").getUri())
                .hasToString("http://host.docker.internal:8081");
        assertThat(DockerHostConfig.reachable(remote, "host.docker.internal")).isSameAs(remote);
    }
}
