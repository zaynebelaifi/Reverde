package com.reverde.resource;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * MS6 - Equipment management and resource allocation.
 * Owns the equipment inventory, resource categories and equipment allocations to recovery projects.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableFeignClients
public class ResourceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ResourceApplication.class, args);
    }
}
