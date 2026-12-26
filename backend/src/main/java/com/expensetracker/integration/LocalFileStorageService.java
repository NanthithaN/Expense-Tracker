package com.expensetracker.integration;

import com.expensetracker.config.AppProperties;
import com.expensetracker.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Local filesystem storage for development/testing.
 * Replace with a persistent object store (e.g. MinIO / S3-compatible non-AWS storage) in production.
 */
@Service
public class LocalFileStorageService implements FileStorageService {

    private final Path baseDir;

    public LocalFileStorageService(AppProperties appProperties) {
        this.baseDir = Paths.get(appProperties.storage().localDir()).toAbsolutePath().normalize();
    }

    @Override
    public String store(String fileKey, byte[] content) {
        try {
            Files.createDirectories(baseDir);
            Path target = resolveSafe(fileKey);
            Files.write(target, content);
            return fileKey;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store file: " + fileKey, e);
        }
    }

    @Override
    public byte[] load(String fileKey) {
        try {
            Path target = resolveSafe(fileKey);
            if (!Files.exists(target)) {
                throw new ResourceNotFoundException("Summary file not found");
            }
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read file: " + fileKey, e);
        }
    }

    @Override
    public boolean exists(String fileKey) {
        return Files.exists(resolveSafe(fileKey));
    }

    private Path resolveSafe(String fileKey) {
        Path resolved = baseDir.resolve(fileKey).normalize();
        if (!resolved.startsWith(baseDir)) {
            throw new IllegalArgumentException("Invalid file key");
        }
        return resolved;
    }
}
