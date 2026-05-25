package com.financetracker.transaction.repository;

import com.financetracker.transaction.entity.Transaction;
import com.financetracker.transaction.entity.TransactionType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * TUTORIAL: JPQL Queries and Aggregate Results
 * ----------------------------------------------
 * JPQL (Java Persistence Query Language) looks like SQL but operates on
 * entity class names and field names — not table/column names.
 * Hibernate translates JPQL to the appropriate SQL for our database.
 *
 *   SQL:   SELECT * FROM transactions WHERE user_id = 1
 *   JPQL:  SELECT t FROM Transaction t WHERE t.user.id = 1
 *
 * THE OPTIONAL FILTER TRICK in findFiltered():
 *   Each filter uses: (:param IS NULL OR field = :param)
 *   When param is null, the IS NULL check is TRUE, so the condition is
 *   skipped entirely — that filter becomes inactive.
 *   One query handles all 16 combinations of 4 optional filters with no code branching.
 *
 * PAGINATION with Pageable:
 *   Pass a Pageable to a query method → Spring Data adds LIMIT + OFFSET automatically.
 *   Return Page<T> → includes total element count, total pages, current page, and content.
 *   The client uses this to build pagination UI.
 *   Pageable.unpaged() is used when we want all results (e.g. CSV export).
 *
 * AGGREGATE QUERIES returning List<Object[]>:
 *   JPQL GROUP BY queries that select multiple computed columns return Object[].
 *   Each Object[] is one row:
 *     getMonthlySummary:      row[0]=TransactionType, row[1]=BigDecimal SUM
 *     getMonthlyExpensesByCategory: row[0]=String category, row[1]=BigDecimal SUM
 *   The service layer unpacks these with explicit casts. Verbose but clear.
 *   Alternative: use JPQL constructor expressions or Spring Data Projections.
 *
 * EXTRACT(MONTH FROM date):
 *   PostgreSQL function that pulls the month number (1-12) from a DATE column.
 *   This is why we use Testcontainers (real PostgreSQL) for integration tests —
 *   H2 doesn't support this function identically.
 */
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Paginated, multi-filter query. All filter params are nullable.
     * LOWER() for case-insensitive category match (categories are stored lowercase,
     * but LOWER() guards against any inconsistency).
     */
    @Query("""
        SELECT t FROM Transaction t
        WHERE t.user.id   = :userId
          AND (:type     IS NULL OR t.type             = :type)
          AND (:category IS NULL OR LOWER(t.category) = LOWER(:category))
          AND (:from     IS NULL OR t.date            >= :from)
          AND (:to       IS NULL OR t.date            <= :to)
    """)
    Page<Transaction> findFiltered(
        @Param("userId")   Long userId,
        @Param("type")     TransactionType type,
        @Param("category") String category,
        @Param("from")     LocalDate from,
        @Param("to")       LocalDate to,
        Pageable pageable
    );

    /**
     * Groups transactions by type for a given month.
     * Returns 0, 1, or 2 rows depending on whether there are INCOME, EXPENSE, or both.
     * ReportService initialises both totals to ZERO before iterating — handles missing rows.
     */
    @Query("""
        SELECT t.type, SUM(t.amount) FROM Transaction t
        WHERE t.user.id                  = :userId
          AND EXTRACT(MONTH FROM t.date) = :month
          AND EXTRACT(YEAR  FROM t.date) = :year
        GROUP BY t.type
    """)
    List<Object[]> getMonthlySummary(
        @Param("userId") Long userId,
        @Param("month") int month,
        @Param("year")  int year
    );

    /**
     * Expense totals per category for a given month, sorted highest first.
     * Used by ReportService for the category breakdown in MonthlySummaryResponse.
     */
    @Query("""
        SELECT t.category, SUM(t.amount) FROM Transaction t
        WHERE t.user.id = :userId
          AND t.type    = com.financetracker.transaction.entity.TransactionType.EXPENSE
          AND EXTRACT(MONTH FROM t.date) = :month
          AND EXTRACT(YEAR  FROM t.date) = :year
        GROUP BY t.category
        ORDER BY SUM(t.amount) DESC
    """)
    List<Object[]> getMonthlyExpensesByCategory(
        @Param("userId")   Long userId,
        @Param("month")    int month,
        @Param("year")     int year
    );

    /**
     * Total EXPENSE amount for a specific category in a given month.
     * Used by BudgetService to compare actual spend against the budget limit.
     * Returns null if there are no matching transactions (handled in BudgetService).
     */
    @Query("""
        SELECT SUM(t.amount) FROM Transaction t
        WHERE t.user.id                  = :userId
          AND t.type = com.financetracker.transaction.entity.TransactionType.EXPENSE
          AND LOWER(t.category)          = LOWER(:category)
          AND EXTRACT(MONTH FROM t.date) = :month
          AND EXTRACT(YEAR  FROM t.date) = :year
    """)
    BigDecimal sumExpensesByCategoryAndMonth(
        @Param("userId")   Long userId,
        @Param("category") String category,
        @Param("month")    int month,
        @Param("year")     int year
    );
}
