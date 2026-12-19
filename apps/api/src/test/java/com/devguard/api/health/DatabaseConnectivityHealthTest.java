package com.devguard.api.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DatabaseConnectivityHealthTest {

    @Autowired
    private HealthEndpoint healthEndpoint;

    @Test
    void reportsPostgresDatabaseAsUpWhenConnectionIsAvailable() {
        HealthDescriptor databaseHealth = healthEndpoint.healthForPath("db");

        assertThat(databaseHealth).isNotNull();
        assertThat(databaseHealth.getStatus()).isEqualTo(Status.UP);
    }
}
