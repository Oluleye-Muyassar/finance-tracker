package com.financetracker.auth.dto;

import jakarta.validation.constraints.*;

/**
 * Request body for POST /api/v1/auth/login.
 * Deliberately minimal — only what's needed to authenticate.
 * No name field, no extra data (principle of least information).
 */
public record LoginRequest(
    @Email(message = "Must be a valid email address")
    @NotBlank(message = "Email is required")
    String email,

    @NotBlank(message = "Password is required")
    String password
) {}
