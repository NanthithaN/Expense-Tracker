
package com.expensetracker.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppPropertiesTest {

    @Test
    void testAppPropertiesCreationAndAccessors() {

        AppProperties.Jwt jwt =
                new AppProperties.Jwt("test-secret", 3600000L);

        AppProperties.Storage storage =
                new AppProperties.Storage("./uploads");

        AppProperties.Mail mail =
                new AppProperties.Mail("admin@gmail.com");

        AppProperties.Worker worker =
                new AppProperties.Worker(true, 5000L, 10, 30, 3);

        AppProperties.Cors cors =
                new AppProperties.Cors(
                        List.of("http://localhost:3000",
                                "http://localhost:5173")
                );

        AppProperties properties =
                new AppProperties(jwt, storage, mail, worker, cors);

        // Assert main configuration
        assertNotNull(properties);
        assertEquals(jwt, properties.jwt());
        assertEquals(storage, properties.storage());
        assertEquals(mail, properties.mail());
        assertEquals(worker, properties.worker());
        assertEquals(cors, properties.cors());

        // Assert JWT properties
        assertEquals("test-secret", properties.jwt().secret());
        assertEquals(3600000L, properties.jwt().expirationMs());

        // Assert Storage properties
        assertEquals("./uploads", properties.storage().localDir());

        // Assert Mail properties
        assertEquals("admin@gmail.com", properties.mail().from());

        // Assert Worker properties
        assertTrue(properties.worker().enabled());
        assertEquals(5000L, properties.worker().pollIntervalMs());
        assertEquals(10, properties.worker().batchSize());
        assertEquals(30, properties.worker().leaseSeconds());
        assertEquals(3, properties.worker().maxAttempts());

        // Assert CORS properties
        assertEquals(2, properties.cors().allowedOrigins().size());
        assertTrue(properties.cors().allowedOrigins()
                .contains("http://localhost:3000"));

        // Assert record methods
        AppProperties sameProperties =
                new AppProperties(jwt, storage, mail, worker, cors);

        assertEquals(properties, sameProperties);
        assertEquals(properties.hashCode(), sameProperties.hashCode());
        assertNotNull(properties.toString());
    }

    @Test
    void testDifferentPropertiesAreNotEqual() {

        AppProperties.Jwt jwt1 =
                new AppProperties.Jwt("secret1", 1000L);

        AppProperties.Jwt jwt2 =
                new AppProperties.Jwt("secret2", 2000L);

        assertNotEquals(jwt1, jwt2);
        assertNotEquals(jwt1.hashCode(), jwt2.hashCode());
    }

    @Test
    void testNestedRecordsWithDifferentValues() {

        AppProperties.Storage storage1 =
                new AppProperties.Storage("./uploads");

        AppProperties.Storage storage2 =
                new AppProperties.Storage("./files");

        AppProperties.Mail mail1 =
                new AppProperties.Mail("admin@gmail.com");

        AppProperties.Mail mail2 =
                new AppProperties.Mail("test@gmail.com");

        assertNotEquals(storage1, storage2);
        assertNotEquals(mail1, mail2);

        assertEquals("./uploads", storage1.localDir());
        assertEquals("admin@gmail.com", mail1.from());
    }

    @Test
    void testWorkerWithDisabledConfiguration() {

        AppProperties.Worker worker =
                new AppProperties.Worker(false, 0L, 0, 0, 0);

        assertFalse(worker.enabled());
        assertEquals(0L, worker.pollIntervalMs());
        assertEquals(0, worker.batchSize());
        assertEquals(0, worker.leaseSeconds());
        assertEquals(0, worker.maxAttempts());
    }

    @Test
    void testCorsWithEmptyOrigins() {

        AppProperties.Cors cors =
                new AppProperties.Cors(List.of());

        assertNotNull(cors.allowedOrigins());
        assertTrue(cors.allowedOrigins().isEmpty());
    }
}
