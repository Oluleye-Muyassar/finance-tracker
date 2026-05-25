package com.financetracker.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/v1/auth/refresh.
 *
 * When the access token expires (after 15 min), the client sends the refresh
 * token here to get a new access token + refresh token pair without requiring
 * the user to enter their password again. This is called "silent re-authentication".
 *
 * The refresh token is the long-lived UUID stored in the DB (V3 migration).
 */
public record RefreshRequest(
    @NotBlank(message = "Refresh token is required")
    String refreshToken
) {}
