package com.financetracker.budget.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * TUTORIAL: Nested Records for Structured Responses
 * ---------------------------------------------------
 * Returned by GET /api/v1/budgets/alerts?month=4&year=2026.
 *
 * Example JSON:
 * {
 *   "month": 4,
 *   "year": 2026,
 *   "alerts": [
 *     {
 *       "category": "food",
 *       "limit": 250.00,
 *       "spent": 310.00,
 *       "remaining": -60.00,
 *       "overBudget": true,
 *       "percentUsed": 124.0
 *     }
 *   ]
 * }
 *
 * NESTED RECORD (BudgetAlert inside BudgetAlertResponse):
 *   Nesting records is clean for response shapes that have a natural parent-child
 *   structure. The inner record is a static member — accessible as
 *   BudgetAlertResponse.BudgetAlert in Java code.
 *
 * FIELD MEANINGS:
 *   remaining  — limit - spent. NEGATIVE when over budget. Shows exactly how much over.
 *   overBudget — boolean flag; easy for client to check without doing the math.
 *   percentUsed — e.g. 124.0 means 124% of budget used. Useful for progress bars in UI.
 */
public record BudgetAlertResponse(
    int month,
    int year,
    List<BudgetAlert> alerts
) {
    public record BudgetAlert(
        String     category,
        BigDecimal limit,
        BigDecimal spent,
        BigDecimal remaining,   // negative = over budget
        boolean    overBudget,
        double     percentUsed
    ) {}
}
