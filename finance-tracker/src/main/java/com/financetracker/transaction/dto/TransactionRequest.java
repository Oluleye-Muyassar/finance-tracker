package com.financetracker.transaction.dto;

import com.financetracker.transaction.entity.TransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for POST /api/v1/transactions and PUT /api/v1/transactions/{id}.
 *
 * @NotNull on amount and type — these are non-String types so @NotBlank doesn't apply.
 *   @NotNull ensures the field is present in the JSON (not missing or null).
 *
 * @Positive on amount — rejects zero and negative values.
 *   The DB also has CHECK (amount > 0) as a final safety net, but failing
 *   early in Java gives a cleaner error message than a DB constraint violation.
 *
 * @Size(max=500) on description — prevents unreasonably large free-text input.
 *   Without this, a malicious client could send megabytes of text for every transaction.
 *
 * description is optional (no @NotBlank) — null is acceptable.
 *
 * LocalDate for date — Jackson deserialises "2026-04-15" (ISO-8601 date string)
 *   to LocalDate automatically. Spring Boot configures this by default when
 *   spring-boot-starter-web is on the classpath.
 */
public record TransactionRequest(

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be a positive number")
    BigDecimal amount,

    @NotNull(message = "Type is required: INCOME or EXPENSE")
    TransactionType type,

    @NotBlank(message = "Category is required (e.g. food, rent, salary)")
    String category,

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    String description,

    @NotNull(message = "Date is required (format: YYYY-MM-DD)")
    LocalDate date

) {}
