package com.expensetracker.integration;

import com.expensetracker.config.AppProperties;
import com.expensetracker.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LocalFileStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalFileStorageService createService() {
        AppProperties properties = new AppProperties(
                new AppProperties.Jwt("secret", 3600000),
                new AppProperties.Storage(tempDir.toString()),
                new AppProperties.Mail("test@gmail.com"),
                new AppProperties.Worker(true, 1000, 5, 30, 3),
                new AppProperties.Cors(java.util.List.of("*"))
        );

        return new LocalFileStorageService(properties);
    }

    @Test
    void storeAndLoadFileTest() {
        LocalFileStorageService service = createService();

        String fileKey = "summary.csv";
        byte[] content = "Date,Amount\n2026-12-27,500".getBytes();

        String result = service.store(fileKey, content);

        assertEquals(fileKey, result);
        assertArrayEquals(content, service.load(fileKey));
    }

    @Test
    void storeCreatesBaseDirectoryTest() throws IOException {
        Path newDirectory = tempDir.resolve("new-storage");

        AppProperties properties = new AppProperties(
                null,
                new AppProperties.Storage(newDirectory.toString()),
                null,
                null,
                null
        );

        LocalFileStorageService service =
                new LocalFileStorageService(properties);

        assertFalse(Files.exists(newDirectory));

        service.store("test.txt", "Hello".getBytes());

        assertTrue(Files.exists(newDirectory));
        assertTrue(Files.exists(newDirectory.resolve("test.txt")));
    }

    @Test
    void existsReturnsTrueForExistingFileTest() {
        LocalFileStorageService service = createService();

        service.store("test.txt", "Hello".getBytes());

        assertTrue(service.exists("test.txt"));
    }

    @Test
    void existsReturnsFalseForMissingFileTest() {
        LocalFileStorageService service = createService();

        assertFalse(service.exists("missing.txt"));
    }

    @Test
    void loadMissingFileThrowsResourceNotFoundExceptionTest() {
        LocalFileStorageService service = createService();

        ResourceNotFoundException exception =
                assertThrows(
                        ResourceNotFoundException.class,
                        () -> service.load("missing.txt")
                );

        assertEquals("Summary file not found", exception.getMessage());
    }

    @Test
    void pathTraversalIsRejectedDuringStoreTest() {
        LocalFileStorageService service = createService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.store("../outside.txt", "Hello".getBytes())
        );
    }

    @Test
    void pathTraversalIsRejectedDuringLoadTest() {
        LocalFileStorageService service = createService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.load("../outside.txt")
        );
    }

    @Test
    void pathTraversalIsRejectedDuringExistsTest() {
        LocalFileStorageService service = createService();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.exists("../outside.txt")
        );
    }

    @Test
    void storeOverwritesExistingFileTest() {
        LocalFileStorageService service = createService();

        service.store("summary.txt", "Old content".getBytes());
        service.store("summary.txt", "New content".getBytes());

        assertArrayEquals(
                "New content".getBytes(),
                service.load("summary.txt")
        );
    }

    @Test
    void storeEmptyContentTest() {
        LocalFileStorageService service = createService();

        service.store("empty.txt", new byte[0]);

        assertArrayEquals(new byte[0], service.load("empty.txt"));
    }

    @Test
    void storeIOExceptionIsWrappedTest() {
        LocalFileStorageService service = createService();

        // A nested directory is not created by store().
        // Writing inside it therefore produces an IOException.
        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> service.store(
                                "missing-folder/file.txt",
                                "Hello".getBytes()
                        )
                );

        assertTrue(exception.getMessage().contains("Failed to store file"));
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void loadIOExceptionIsWrappedTest() throws IOException {
        LocalFileStorageService service = createService();

        // A directory exists, but readAllBytes cannot read it as a file.
        Files.createDirectories(tempDir.resolve("directory"));

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> service.load("directory")
                );

        assertTrue(exception.getMessage().contains("Failed to read file"));
        assertInstanceOf(IOException.class, exception.getCause());
    }
}