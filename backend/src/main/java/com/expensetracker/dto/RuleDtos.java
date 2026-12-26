package com.expensetracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RuleDtos {
    private RuleDtos() {}

    public record RuleRequest(
            @NotBlank(message = "Keyword is required")
            @Size(max = 500, message = "Keyword must be at most 500 characters")
            String keyword,

            @NotNull(message = "Category ID is required")
            Long categoryId,

            Boolean active
    ) {}

    public record RuleResponse(
            Long id,
            Long ownerId,
            String keyword,
            Long categoryId,
            String categoryName,
            boolean active
    ) {}

    public record RuleTestRequest(
            @NotBlank(message = "Description is required")
            @Size(max = 255, message = "Description must be at most 255 characters")
            String description,

            @Size(max = 120, message = "Keyword must be at most 120 characters")
            String keyword
    ) {}

    public record RuleTestResponse(
            boolean matched,
            Long ruleId,
            String matchedKeyword,
            Long categoryId,
            String categoryName
    ) {}
}
