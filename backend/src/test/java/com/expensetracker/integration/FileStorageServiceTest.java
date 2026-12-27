package com.expensetracker.integration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @Test
    void fileStorageContractTest() {

        FileStorageService service = new FileStorageService() {

            private byte[] storedContent;
            private String storedKey;

            @Override
            public String store(String fileKey, byte[] content) {
                storedKey = fileKey;
                storedContent = content;
                return fileKey;
            }

            @Override
            public byte[] load(String fileKey) {
                return storedContent;
            }

            @Override
            public boolean exists(String fileKey) {
                return storedKey != null && storedKey.equals(fileKey);
            }
        };

        byte[] content = "Expense Summary".getBytes();

        assertEquals(
                "summary.csv",
                service.store("summary.csv", content)
        );

        assertTrue(service.exists("summary.csv"));
        assertArrayEquals(content, service.load("summary.csv"));
        assertFalse(service.exists("missing.csv"));
    }
}