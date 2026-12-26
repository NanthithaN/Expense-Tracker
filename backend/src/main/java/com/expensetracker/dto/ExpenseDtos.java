package com.expensetracker.dto;

import com.expensetracker.entity.CategorySource;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ExpenseDtos {
    private ExpenseDtos() {}

    public record ExpenseRequest(
            @NotBlank(message = "Description is required")
            @Size(max = 255, message = "Description must be at most 255 characters")
            String description,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @DecimalMax(value = "9999999999.99", message = "Amount exceeds maximum allowed value")
            @Digits(integer = 10, fraction = 2, message = "Amount must have at most 2 decimal places")
            BigDecimal amount,

            @NotNull(message = "Spent date is required")
            @PastOrPresent(message = "Expense date cannot be in the future")
            LocalDate spentOn,

            Long categoryId
    ) {}

    public record ExpenseResponse(
            Long id,
            Long ownerId,
            String description,
            BigDecimal amount,
            String currency,
            LocalDate spentOn,
            Long categoryId,
            String categoryName,
            String categoryColor,
            CategorySource setBy,
            Long ruleId,
            boolean approved,
            Instant createdAt
    ) {}

    public record CursorPageResponse<T>(
            List<T> items,
            String nextCursor,
            boolean hasNext
    ) {}
}
