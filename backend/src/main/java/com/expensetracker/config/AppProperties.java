package com.expensetracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Storage storage,
        Mail mail,
        Worker worker,
        Cors cors
) {
    public record Jwt(String secret, long expirationMs) {}
    public record Storage(String localDir) {}
    public record Mail(String from) {}
    public record Worker(boolean enabled, long pollIntervalMs, int batchSize, int leaseSeconds, int maxAttempts) {}
    public record Cors(List<String> allowedOrigins) {}
}
