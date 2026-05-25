package com.financetracker.exception;

/**
 * Thrown (or the status set directly) when rate limiting kicks in.
 * Maps to HTTP 429 Too Many Requests.
 *
 * In our implementation, RateLimitFilter writes the 429 directly to the
 * response (before Spring's exception handling runs). This exception exists
 * for completeness — if you move rate limiting into the service layer later,
 * you can throw this and GlobalExceptionHandler will handle it.
 */
public class TooManyRequestsException extends RuntimeException {
    public TooManyRequestsException(String message) { super(message); }
}
