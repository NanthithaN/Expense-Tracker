package com.expensetracker.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppPropertiesTest {

    @Test
    void holdsAllNestedConfigurationRecords() {
        AppProperties props = new AppProperties(
                new AppProperties.Jwt("secret-key-at-least-32-characters", 3600000L),
                new AppProperties.Storage("./data"),
                new AppProperties.Mail("from@test.com"),
                new AppProperties.Worker(true, 2000L, 10, 60, 5),
                new AppProperties.Cors(List.of("http://localhost:5173"))
        );

        assertEquals("secret-key-at-least-32-characters", props.jwt().secret());
        assertEquals(3600000L, props.jwt().expirationMs());
        assertEquals("./data", props.storage().localDir());
        assertEquals("from@test.com", props.mail().from());
        assertTrue(props.worker().enabled());
        assertEquals(2000L, props.worker().pollIntervalMs());
        assertEquals(10, props.worker().batchSize());
        assertEquals(60, props.worker().leaseSeconds());
        assertEquals(5, props.worker().maxAttempts());
        assertEquals(List.of("http://localhost:5173"), props.cors().allowedOrigins());
    }
}
