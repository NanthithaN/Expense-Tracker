package com.expensetracker.integration;

public interface FileStorageService {
    String store(String fileKey, byte[] content);
    byte[] load(String fileKey);
    boolean exists(String fileKey);
}
