package com.financetracker.auth.dto;

/**
 * Generic single-field response for operations that just need to confirm success.
 * Used by POST /auth/logout → { "message": "Logged out successfully" }
 * Returning a body (instead of 204 No Content) makes the API self-documenting.
 */
public record MessageResponse(String message) {}
