package com.financetracker.report.dto;

import java.math.BigDecimal;

/**
 * A single category's total spend within a month.
 * Part of MonthlySummaryResponse.expensesByCategory list.
 *
 * Example JSON:  { "category": "rent", "amount": 1200.00 }
 *
 * Sorted highest-spend first (ORDER BY SUM DESC in TransactionRepository).
 * This makes the most significant spending categories appear at the top in the UI.
 */
public record CategoryBreakdown(String category, BigDecimal amount) {}
