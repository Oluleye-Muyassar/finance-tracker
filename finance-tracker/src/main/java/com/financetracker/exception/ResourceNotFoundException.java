package com.financetracker.exception;

/**
 * TUTORIAL: Custom Exceptions and Why RuntimeException
 * ------------------------------------------------------
 * Thrown when a resource doesn't exist OR belongs to another user.
 * Maps to HTTP 404 Not Found in GlobalExceptionHandler.
 *
 * WHY EXTEND RuntimeException (not Exception)?
 *   Checked exceptions (extending Exception) must be declared in every method
 *   signature with "throws" and caught by every caller — spreading error handling
 *   throughout the codebase. This is boilerplate-heavy and obscures business logic.
 *
 *   Unchecked exceptions (extending RuntimeException) propagate up automatically
 *   until caught by GlobalExceptionHandler at the top. Service methods stay clean.
 *   Spring's own exceptions (UsernameNotFoundException, etc.) are also unchecked.
 *
 * WHY 404 FOR WRONG-OWNER ACCESS (not 403 Forbidden)?
 *   403 Forbidden reveals: "this resource EXISTS but you can't access it."
 *   That leaks information about other users' data — an information disclosure.
 *   404 Not Found reveals nothing: "I found nothing for you with this ID."
 *   This pattern is called "security through ambiguity" — not a silver bullet,
 *   but a standard defensive practice in multi-tenant REST APIs.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
