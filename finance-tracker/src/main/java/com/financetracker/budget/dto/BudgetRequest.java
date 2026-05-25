package com.financetracker.budget.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/**
 * Request body for POST /api/v1/budgets.
 * Used for both create AND update (upsert pattern in BudgetService).
 *
 * @Min(1) @Max(12) on month — validates the range at the DTO level.
 *   The DB also has CHECK (month BETWEEN 1 AND 12) as a safety net.
 *   Failing early in Java gives a cleaner 400 error than a DB constraint violation.
 *
 * @Min(2000) on year — reasonable lower bound; prevents obviously wrong input.
 */
public record BudgetRequest(
    @NotBlank(message = "Category is required") String category,
    @NotNull @Positive(message = "Limit must be a positive amount") BigDecimal limitAmount,
    @NotNull @Min(value = 1, message = "Month must be 1-12") @Max(value = 12, message = "Month must be 1-12") Integer month,
    @NotNull @Min(value = 2000, message = "Year must be 2000 or later") Integer year
) {}
