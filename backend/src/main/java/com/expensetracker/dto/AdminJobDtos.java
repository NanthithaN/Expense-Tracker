package com.expensetracker.dto;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;

import java.time.Instant;
import java.time.LocalDate;

public final class AdminJobDtos {
    private AdminJobDtos() {}

    public record AdminJobResponse(
            Long id,
            Long ownerId,
            String ownerEmail,
            LocalDate periodFrom,
            LocalDate periodTo,
            DeliveryMethod delivery,
            JobStatus status,
            String fileKey,
            String lastError,
            String errorHistory,
            int attemptCount,
            Instant nextAttemptAt,
            Instant createdAt,
            Instant finishedAt
    ) {}
}
