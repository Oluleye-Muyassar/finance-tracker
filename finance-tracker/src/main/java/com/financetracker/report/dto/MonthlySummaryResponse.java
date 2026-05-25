package com.financetracker.report.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * TUTORIAL: Monthly Financial Summary Response
 * ---------------------------------------------
 * Returned by GET /api/v1/reports/summary?month=4&year=2026.
 *
 * Example JSON:
 * {
 *   "month": 4,
 *   "year": 2026,
 *   "totalIncome": 5000.00,
 *   "totalExpenses": 1500.00,
 *   "balance": 3500.00,
 *   "expensesByCategory": [
 *     { "category": "rent", "amount": 1200.00 },
 *     { "category": "food", "amount": 300.00 }
 *   ]
 * }
 *
 * FIELD MEANINGS:
 *   totalIncome       — sum of all INCOME transactions in this month
 *   totalExpenses     — sum of all EXPENSE transactions in this month
 *   balance           — totalIncome - totalExpenses (negative = overspent)
 *   expensesByCategory — expenses grouped by category, sorted highest first
 *
 * HOW IT'S BUILT (in ReportService):
 *   Two separate DB queries are combined in Java:
 *   Query 1 → getMonthlySummary()           → gives income + expense totals
 *   Query 2 → getMonthlyExpensesByCategory() → gives per-category breakdown
 *   This approach is simpler to read and test than a single complex query.
 *
 * CACHING:
 *   This response is cached by ReportService with key userId-month-year.
 *   It's evicted whenever any transaction is created, updated, or deleted.
 */
public record MonthlySummaryResponse(
    int month,
    int year,
    BigDecimal totalIncome,
    BigDecimal totalExpenses,
    BigDecimal balance,
    List<CategoryBreakdown> expensesByCategory
) {}
