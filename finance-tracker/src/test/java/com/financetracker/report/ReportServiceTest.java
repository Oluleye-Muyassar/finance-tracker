package com.financetracker.report;

import com.financetracker.report.service.ReportService;
import com.financetracker.transaction.entity.TransactionType;
import com.financetracker.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * TUTORIAL: Testing Aggregate / Computation Logic
 * ------------------------------------------------
 * ReportService has no web layer, no DB calls, no HTTP — it's pure Java.
 * We mock the repository to return pre-built Object[] rows (exactly what
 * the DB would return from GROUP BY queries) and verify that ReportService
 * correctly unpacks them and computes the summary.
 *
 * WHAT WE'RE REALLY TESTING:
 *   - Does it correctly accumulate INCOME vs EXPENSE totals from Object[] rows?
 *   - Does it handle the case where one type has no transactions? (ZERO initialisation)
 *   - Does it correctly map category rows to CategoryBreakdown DTOs?
 *   - Is balance = income - expenses computed correctly?
 *
 * isEqualByComparingTo() vs isEqualTo() for BigDecimal:
 *   new BigDecimal("5000").equals(new BigDecimal("5000.00")) → FALSE
 *   (equals() considers scale; 5000 and 5000.00 have different scales)
 *
 *   new BigDecimal("5000").compareTo(new BigDecimal("5000.00")) → 0  (equal value)
 *   isEqualByComparingTo() uses compareTo() → TRUE
 *
 *   Always use isEqualByComparingTo() when comparing BigDecimal values in tests.
 *
 * THREE SCENARIOS:
 *   1. Both income and expenses — normal month
 *   2. No transactions at all — ZERO initialisation test
 *   3. Income only — tests that expenses default to ZERO when no EXPENSE rows
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock TransactionRepository transactionRepository;
    @InjectMocks ReportService reportService;

    @Test
    void getMonthlySummary_computesTotalsAndBalance_correctly() {
        // Simulate GROUP BY type result: two rows from DB
        when(transactionRepository.getMonthlySummary(1L, 4, 2026)).thenReturn(List.of(
            new Object[]{TransactionType.INCOME,  new BigDecimal("5000.00")},
            new Object[]{TransactionType.EXPENSE, new BigDecimal("3200.00")}
        ));
        // Simulate GROUP BY category result: three expense categories
        when(transactionRepository.getMonthlyExpensesByCategory(1L, 4, 2026)).thenReturn(List.of(
            new Object[]{"rent",      new BigDecimal("1500.00")},
            new Object[]{"food",      new BigDecimal("1200.00")},
            new Object[]{"transport", new BigDecimal("500.00")}
        ));

        var result = reportService.getMonthlySummary(1L, 4, 2026);

        assertThat(result.totalIncome()).isEqualByComparingTo("5000.00");
        assertThat(result.totalExpenses()).isEqualByComparingTo("3200.00");
        assertThat(result.balance()).isEqualByComparingTo("1800.00");  // 5000 - 3200
        assertThat(result.expensesByCategory()).hasSize(3);
        // First category should be rent (highest spend — ORDER BY SUM DESC from DB)
        assertThat(result.expensesByCategory().get(0).category()).isEqualTo("rent");
    }

    @Test
    void getMonthlySummary_returnsAllZeroes_whenNoTransactions() {
        // Empty month — both queries return no rows
        when(transactionRepository.getMonthlySummary(1L, 1, 2026)).thenReturn(List.of());
        when(transactionRepository.getMonthlyExpensesByCategory(1L, 1, 2026)).thenReturn(List.of());

        var result = reportService.getMonthlySummary(1L, 1, 2026);

        // All values should be ZERO — not null — important for JSON serialisation and UI display
        assertThat(result.totalIncome()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.totalExpenses()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.balance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.expensesByCategory()).isEmpty();
    }

    @Test
    void getMonthlySummary_handlesIncomeOnly_expensesDefaultToZero() {
        // Only one row returned from GROUP BY — no EXPENSE transactions this month
        when(transactionRepository.getMonthlySummary(1L, 4, 2026)).thenReturn(List.of(
            new Object[]{TransactionType.INCOME, new BigDecimal("3000.00")}
        ));
        when(transactionRepository.getMonthlyExpensesByCategory(1L, 4, 2026)).thenReturn(List.of());

        var result = reportService.getMonthlySummary(1L, 4, 2026);

        assertThat(result.totalIncome()).isEqualByComparingTo("3000.00");
        // expenses initialised to ZERO in service — no NPE
        assertThat(result.totalExpenses()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.balance()).isEqualByComparingTo("3000.00");
    }
}
