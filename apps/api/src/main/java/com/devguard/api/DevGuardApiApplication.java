package com.devguard.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DevGuardApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(DevGuardApiApplication.class, args);
    }
}
