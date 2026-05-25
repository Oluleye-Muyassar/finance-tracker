package com.financetracker.budget.dto;

import com.financetracker.budget.entity.Budget;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response shape for a single budget entry.
 * Static factory from(Budget) follows the same Mapper Pattern as TransactionResponse.
 * Never expose the Budget entity directly — it has a lazy-loaded User field.
 */
public record BudgetResponse(
    Long id,
    String category,
    BigDecimal limitAmount,
    int month,
    int year,
    LocalDateTime createdAt
) {
    public static BudgetResponse from(Budget b) {
        return new BudgetResponse(b.getId(), b.getCategory(), b.getLimitAmount(),
            b.getMonth(), b.getYear(), b.getCreatedAt());
    }
}
