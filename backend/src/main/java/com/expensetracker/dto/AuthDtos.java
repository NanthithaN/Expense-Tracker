package com.expensetracker.dto;

import com.expensetracker.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Valid email is required")
            String email,
            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record RegisterRequest(
            @NotBlank(message = "Name is required")
            String name,
            @NotBlank(message = "Email is required")
            @Email(message = "Valid email is required")
            String email,
            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record UserInfo(
            Long id,
            String name,
            String email,
            Role role,
            Long assignedCategoryId,
            String assignedCategoryName
    ) {}

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInMs,
            UserInfo user
    ) {}
}
