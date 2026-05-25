package com.financetracker.exception;

/**
 * Thrown when registration uses an already-registered email.
 * Maps to HTTP 409 Conflict in GlobalExceptionHandler.
 *
 * WHY 409 CONFLICT (not 400 Bad Request)?
 *   400 Bad Request = the input is malformed (invalid format, missing field).
 *   409 Conflict    = the input is valid but conflicts with current server state.
 *   The email format is valid — it just happens to be taken. 409 is correct.
 */
public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException(String message) { super(message); }
}
