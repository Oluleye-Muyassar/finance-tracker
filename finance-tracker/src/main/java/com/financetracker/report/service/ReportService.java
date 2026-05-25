package com.financetracker.report.service;

import com.financetracker.report.dto.*;
import com.financetracker.transaction.entity.TransactionType;
import com.financetracker.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

/**
 * TUTORIAL: Aggregation Service — Processing GROUP BY Query Results
 * -----------------------------------------------------------------
 * This service assembles the monthly financial summary from two
 * aggregate database queries. No entities are loaded — only computed values.
 *
 * TWO-QUERY STRATEGY:
 *   We use two focused queries rather than one complex join query because:
 *   - Each query is simpler to read and understand
 *   - Each is independently testable in ReportServiceTest (mock returns Object[])
 *   - Performance difference is negligible for personal finance volumes
 *
 * UNPACKING Object[] RESULTS:
 *   Aggregate JPQL queries (GROUP BY + SUM) return List<Object[]>.
 *   Each Object[] is one row from the database result set.
 *
 *   For getMonthlySummary:
 *     row[0] → TransactionType enum (INCOME or EXPENSE)
 *     row[1] → BigDecimal (the SUM amount)
 *
 *   We iterate and cast explicitly. Alternatives:
 *   - JPQL constructor expressions: SELECT NEW com.example.Dto(t.type, SUM(t.amount))
 *   - Spring Data Projections: interface-based mapping
 *   Object[] is the simplest for small result sets like this.
 *
 * ZERO INITIALISATION:
 *   We start income and expenses at BigDecimal.ZERO.
 *   If a user has no INCOME transactions this month, the DB returns only one row
 *   (the EXPENSE row). Without initialising to ZERO, income would be null.
 *
 * CACHING:
 *   @Cacheable caches the result keyed by userId-month-year.
 *   The cache is evicted by @CacheEvict in TransactionService on any mutation.
 *   TTL (5 minutes from CacheConfig) provides a safety net even without eviction.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final TransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    @Cacheable(value = "monthlySummary", key = "#userId + '-' + #month + '-' + #year")
    public MonthlySummaryResponse getMonthlySummary(Long userId, int month, int year) {

        // --- Step 1: Get INCOME and EXPENSE totals ---
        BigDecimal income   = BigDecimal.ZERO;  // default if no INCOME transactions this month
        BigDecimal expenses = BigDecimal.ZERO;  // default if no EXPENSE transactions this month

        for (Object[] row : transactionRepository.getMonthlySummary(userId, month, year)) {
            TransactionType type   = (TransactionType) row[0];
            BigDecimal      amount = (BigDecimal)       row[1];
            if (type == TransactionType.INCOME)  income   = amount;
            if (type == TransactionType.EXPENSE) expenses = amount;
        }

        // --- Step 2: Get expense breakdown by category ---
        List<CategoryBreakdown> breakdown = transactionRepository
            .getMonthlyExpensesByCategory(userId, month, year)
            .stream()
            .map(row -> new CategoryBreakdown(
                (String)     row[0],   // category name
                (BigDecimal) row[1]    // total spent in that category
            ))
            .toList();

        // --- Step 3: Assemble and return ---
        return new MonthlySummaryResponse(
            month, year,
            income,
            expenses,
            income.subtract(expenses),  // balance; BigDecimal.subtract() for exact arithmetic
            breakdown
        );
    }
}
