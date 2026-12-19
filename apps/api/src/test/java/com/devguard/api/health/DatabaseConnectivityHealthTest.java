package com.devguard.api.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.devguard.api.testutil.TestConfigSecrets;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DatabaseConnectivityHealthTest {

    @DynamicPropertySource
    static void testSecrets(DynamicPropertyRegistry registry) {
        registry.add("MONITOR_CONFIG_ENCRYPTION_KEY", TestConfigSecrets::monitorEncryptionKey);
    }

    @Autowired
    private HealthEndpoint healthEndpoint;

    @Test
    void reportsPostgresDatabaseAsUpWhenConnectionIsAvailable() {
        HealthDescriptor databaseHealth = healthEndpoint.healthForPath("db");

        assertThat(databaseHealth).isNotNull();
        assertThat(databaseHealth.getStatus()).isEqualTo(Status.UP);
    }
}
