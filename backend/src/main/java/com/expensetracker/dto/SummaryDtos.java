package com.expensetracker.dto;

import com.expensetracker.entity.DeliveryMethod;
import com.expensetracker.entity.JobStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;
import java.time.LocalDate;

public final class SummaryDtos {
    private SummaryDtos() {}

    public record SummaryCreateRequest(
            @NotNull(message = "periodFrom is required")
            @PastOrPresent(message = "periodFrom cannot be in the future")
            LocalDate periodFrom,

            @NotNull(message = "periodTo is required")
            @PastOrPresent(message = "periodTo cannot be in the future")
            LocalDate periodTo,

            @NotNull(message = "delivery is required")
            DeliveryMethod delivery
    ) {}

    public record SummaryJobResponse(
            Long id,
            Long ownerId,
            LocalDate periodFrom,
            LocalDate periodTo,
            DeliveryMethod delivery,
            JobStatus status,
            String fileKey,
            String lastError,
            int attemptCount,
            Instant nextAttemptAt,
            Instant createdAt,
            Instant finishedAt
    ) {}
}
