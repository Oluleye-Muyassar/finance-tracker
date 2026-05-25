package com.financetracker.auth.dto;

import jakarta.validation.constraints.*;

/**
 * TUTORIAL: DTOs and Bean Validation
 * ------------------------------------
 * DTO = Data Transfer Object. Its only job is to carry data across a boundary —
 * here from the JSON request body into the application.
 *
 * WHY NOT USE THE User ENTITY DIRECTLY AS THE REQUEST BODY?
 *   Exposing JPA entities as request bodies is dangerous:
 *   - Clients could send fields like `id` or `createdAt` (mass assignment attack)
 *   - Adding a DB column would change the API contract accidentally
 *   - Validation annotations would pollute the data model
 *   DTOs give a clean, stable, explicit API contract.
 *
 * WHY A RECORD (not a class)?
 *   Java records (Java 16+) are immutable data carriers. A record auto-generates:
 *   - Constructor with all fields
 *   - Accessors: name(), email(), password() (no "get" prefix)
 *   - equals(), hashCode(), toString()
 *   Perfect for request DTOs that should never change after deserialisation.
 *
 * BEAN VALIDATION:
 *   Annotations from jakarta.validation. Processed when the controller parameter
 *   has @Valid. If any check fails, Spring throws MethodArgumentNotValidException
 *   → GlobalExceptionHandler maps it to HTTP 400 with the error message.
 *
 *   @NotBlank  — field must not be null, empty "", or whitespace only
 *   @Email     — must match email format (contains @, valid domain, etc.)
 *                Note: @Email alone passes on null → always pair with @NotBlank
 *   @Size(min) — string must be at least this many characters
 */
public record RegisterRequest(

    @NotBlank(message = "Name is required")
    String name,

    @Email(message = "Must be a valid email address")
    @NotBlank(message = "Email is required")
    String email,

    /**
     * The raw password — only ever lives in this DTO.
     * By the time it reaches the database, AuthService has hashed it with BCrypt.
     * We never store or log the plain-text password.
     */
    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    String password

) {}
