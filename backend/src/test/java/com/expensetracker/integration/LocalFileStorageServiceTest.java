package com.expensetracker.integration;

import com.expensetracker.config.AppProperties;
import com.expensetracker.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalFileStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalFileStorageService service() {
        AppProperties props = new AppProperties(
                new AppProperties.Jwt("test-secret-at-least-32-characters-long", 3600000),
                new AppProperties.Storage(tempDir.toString()),
                new AppProperties.Mail("from@test.com"),
                new AppProperties.Worker(true, 2000, 10, 60, 5),
                new AppProperties.Cors(List.of("*"))
        );
        return new LocalFileStorageService(props);
    }

    @Test
    void storeLoadAndExistsWork() {
        LocalFileStorageService s = service();
        byte[] content = "hello,csv".getBytes(StandardCharsets.UTF_8);
        assertFalse(s.exists("a.csv"));
        assertEquals("a.csv", s.store("a.csv", content));
        assertTrue(s.exists("a.csv"));
        assertArrayEquals(content, s.load("a.csv"));
    }

    @Test
    void loadMissingThrowsNotFoundAndTraversalRejected() {
        LocalFileStorageService s = service();
        assertThrows(ResourceNotFoundException.class, () -> s.load("missing.csv"));
        assertThrows(IllegalArgumentException.class, () -> s.store("../escape.csv", new byte[0]));
    }
}
