package com.financetracker.exception;

import org.springframework.http.*;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * TUTORIAL: Global Exception Handler — @RestControllerAdvice
 * -----------------------------------------------------------
 * Without this class, unhandled exceptions return Spring Boot's default
 * "Whitelabel Error Page" or a verbose JSON error with stack traces.
 * This class intercepts ALL exceptions from ALL controllers and converts
 * them into clean, consistent ErrorResponse JSON with the correct HTTP status.
 *
 * @RestControllerAdvice = @ControllerAdvice + @ResponseBody
 *   @ControllerAdvice — applies globally to all @RestController classes
 *   @ResponseBody     — serialises return values to JSON (no need for ResponseEntity body)
 *
 * @ExceptionHandler(SomeException.class):
 *   Spring scans for these annotations. When a matching exception propagates
 *   up to the DispatcherServlet without being caught, Spring calls the
 *   corresponding handler method.
 *
 * HANDLER ORDER:
 *   Spring picks the MOST SPECIFIC matching handler.
 *   The catch-all Exception.class handler only fires if nothing more specific matches.
 *   ResourceNotFoundException matches before the generic Exception handler.
 *
 * EXCEPTION → HTTP STATUS MAPPING:
 *   ResourceNotFoundException          → 404 Not Found
 *   EmailAlreadyExistsException        → 409 Conflict
 *   InvalidTokenException              → 401 Unauthorized
 *   TooManyRequestsException           → 429 Too Many Requests
 *   MethodArgumentNotValidException    → 400 Bad Request  (@Valid failures)
 *   BadCredentialsException            → 401 Unauthorized (wrong password)
 *   Exception (catch-all)              → 500 Internal Server Error
 *
 * SECURITY NOTE on BadCredentialsException:
 *   We return "Invalid email or password" — never which one was wrong.
 *   If we said "email not found", attackers could enumerate registered emails.
 *   Generic message = no information leakage.
 *
 * SECURITY NOTE on catch-all Exception:
 *   We return a generic message and do NOT echo ex.getMessage().
 *   Stack traces, class names, and SQL errors in the response would help attackers.
 *   Log the real exception server-side (the AOP LoggingAspect does this automatically).
 *
 * build() private helper:
 *   Avoids repeating ResponseEntity + ErrorResponse boilerplate in every handler.
 *   DRY (Don't Repeat Yourself) applied to error handling.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> conflict(EmailAlreadyExistsException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> invalidToken(InvalidTokenException ex) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> tooMany(TooManyRequestsException ex) {
        return build(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
    }

    /**
     * Handles @Valid failures.
     * MethodArgumentNotValidException.getBindingResult() contains all field errors.
     * We collect all messages into a single comma-separated string so the client
     * knows every field that failed — not just the first one.
     * Example: "Name is required, Password must be at least 8 characters"
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors()
            .stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /** Wrong email or password during login. Generic message — no enumeration. */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> badCreds(BadCredentialsException ex) {
        return build(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    /** Catch-all — something unexpected happened. Generic message for security. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> generic(Exception ex) {
        // LoggingAspect already logs the real exception — no need to echo it here
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(
            status.value(),
            status.getReasonPhrase(),
            message,
            LocalDateTime.now()
        ));
    }
}
