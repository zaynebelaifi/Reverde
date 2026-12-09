package com.reverde.recovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class RecoveryApplication {
    public static void main(String[] args) {
        SpringApplication.run(RecoveryApplication.class, args);
    }
}
