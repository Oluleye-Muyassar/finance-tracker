package com.financetracker.auth.dto;

/**
 * Response body returned by /register, /login, and /refresh.
 *
 * accessToken  — short-lived JWT (15 min).
 *                Client sends this on every request:
 *                  Authorization: Bearer <accessToken>
 *
 * refreshToken — long-lived opaque UUID (30 days).
 *                Client stores this securely (HttpOnly cookie or secure storage).
 *                Sent only to POST /auth/refresh when the access token expires.
 *                NEVER sent on regular API calls.
 *
 * expiresIn    — access token lifetime in milliseconds.
 *                Client uses this to schedule a proactive refresh:
 *                  setTimeout(silentRefresh, expiresIn - 30_000)  // refresh 30s early
 *                This prevents the user from ever experiencing an expired-token error.
 *
 * email, name  — echoed back so the client can display them without decoding the JWT.
 */
public record AuthResponse(
    String accessToken,
    String refreshToken,
    String email,
    String name,
    long   expiresIn
) {}
