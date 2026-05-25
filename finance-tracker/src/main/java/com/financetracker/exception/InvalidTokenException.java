package com.financetracker.exception;

/**
 * Thrown when a refresh token is invalid (not found, revoked, or expired).
 * Maps to HTTP 401 Unauthorized in GlobalExceptionHandler.
 *
 * We give specific messages ("revoked" vs "expired") to help clients understand
 * why their refresh failed — though both result in the same HTTP 401 status.
 * The client should redirect the user to the login screen on receiving this.
 */
public class InvalidTokenException extends RuntimeException {
    public InvalidTokenException(String message) { super(message); }
}
