package com.financetracker.exception;

import java.time.LocalDateTime;

/**
 * TUTORIAL: Consistent Error Response Shape
 * ------------------------------------------
 * Every error response from the API has this same JSON shape.
 * Without it, different errors would return different formats, forcing
 * the client to handle each exception type differently.
 *
 * Example 404 response:
 * {
 *   "status": 404,
 *   "error": "Not Found",
 *   "message": "Transaction not found: 42",
 *   "timestamp": "2026-04-30T14:30:00"
 * }
 *
 * WHY INCLUDE "status" IN THE BODY?
 *   Some HTTP clients (mobile apps, fetch with certain configs) read the body
 *   before the status code. Including the numeric status in the body means they
 *   don't need special logic to extract the HTTP status line separately.
 *
 * WHY INCLUDE "timestamp"?
 *   When a user reports an error ("it failed at 2:30 PM"), you can correlate
 *   the timestamp + correlationId in the response header to find the exact
 *   log entry in your log aggregator (Datadog, Loki, CloudWatch).
 *
 * This DTO is only created inside GlobalExceptionHandler.build() — never exposed
 * as a request body, so no validation annotations needed.
 */
public record ErrorResponse(
    int           status,
    String        error,      // HTTP reason phrase: "Not Found", "Bad Request", etc.
    String        message,    // human-readable description of what went wrong
    LocalDateTime timestamp   // when the error occurred — useful for log correlation
) {}
