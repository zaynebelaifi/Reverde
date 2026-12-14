package com.reverde.forestbiodiversity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class ForestBiodiversityApplication {
    public static void main(String[] args) {
        SpringApplication.run(ForestBiodiversityApplication.class, args);
    }
}
