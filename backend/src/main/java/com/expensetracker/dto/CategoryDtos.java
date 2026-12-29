package com.expensetracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {
    private CategoryDtos() {}

    public record CategoryRequest(
            @NotBlank(message = "Category name is required")
            @Size(max = 80, message = "Category name must be at most 80 characters")
            String name,

            @NotBlank(message = "Color is required")
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a 6-digit hex code (e.g. #2563EB)")
            String color,

            Long parentId
    ) {}

    public record CategoryResponse(
            Long id,
            Long ownerId,
            String name,
            String color,
            Long parentId,
            String parentName,
            boolean active
    ) {}
}
