package com.reverde.incident.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.cloud.loadbalancer.core.DelegatingServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Flux;

@Configuration
@ConditionalOnProperty("reverde.docker.host")
@LoadBalancerClients(defaultConfiguration = DockerHostConfig.Instances.class)
public class DockerHostConfig {

    public static class Instances {
        @Bean
        public ServiceInstanceListSupplier dockerHostInstances(ConfigurableApplicationContext context,
                                                              @Value("${reverde.docker.host}") String dockerHost) {
            ServiceInstanceListSupplier eureka =
                    ServiceInstanceListSupplier.builder().withBlockingDiscoveryClient().build(context);
            return new DelegatingServiceInstanceListSupplier(eureka) {
                @Override
                public Flux<List<ServiceInstance>> get() {
                    return delegate.get().map(list -> list.stream().map(i -> reachable(i, dockerHost)).toList());
                }
            };
        }
    }

    public static ServiceInstance reachable(ServiceInstance instance, String dockerHost) {
        if (!"localhost".equals(instance.getHost()) && !"127.0.0.1".equals(instance.getHost())) return instance;
        return new DefaultServiceInstance(instance.getInstanceId(), instance.getServiceId(), dockerHost,
                instance.getPort(), instance.isSecure(), instance.getMetadata());
    }
}
