package com.devguard.api.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:devguard-health;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
class DatabaseConnectivityHealthTest {

    @Autowired
    private HealthEndpoint healthEndpoint;

    @Test
    void reportsDatabaseAsUpWhenConnectionIsAvailable() {
        HealthDescriptor databaseHealth = healthEndpoint.healthForPath("db");

        assertThat(databaseHealth).isNotNull();
        assertThat(databaseHealth.getStatus()).isEqualTo(Status.UP);
    }
}
