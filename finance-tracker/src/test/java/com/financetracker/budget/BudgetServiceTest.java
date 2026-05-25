package com.financetracker.budget;

import com.financetracker.budget.dto.BudgetRequest;
import com.financetracker.budget.entity.Budget;
import com.financetracker.budget.repository.BudgetRepository;
import com.financetracker.budget.service.BudgetService;
import com.financetracker.exception.ResourceNotFoundException;
import com.financetracker.transaction.repository.TransactionRepository;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * TUTORIAL: Testing the Upsert Pattern and Alert Logic
 * ------------------------------------------------------
 * BudgetService has two distinct pieces of logic worth unit testing:
 *
 * 1. UPSERT in createOrUpdate():
 *    Two paths exist:
 *      a) No budget exists for this slot → a NEW Budget is built and saved
 *      b) A budget already exists → the EXISTING budget is updated and saved
 *    We test both paths with separate test methods.
 *
 * 2. ALERT computation in getAlerts():
 *    For each budget we query actual spend and compute derived fields.
 *    We test:
 *      a) Over-budget scenario (spent > limit)
 *      b) Under-budget scenario (spent < limit)
 *      c) No transactions → spent defaults to ZERO (null guard)
 *
 * OWNERSHIP CHECK for delete():
 *    Same pattern as TransactionService — filter by both id AND userId.
 *    Test verifies delete() is never called when ownership fails.
 */
@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock BudgetRepository      budgetRepository;
    @Mock TransactionRepository transactionRepository;
    @Mock UserRepository        userRepository;
    @InjectMocks BudgetService  budgetService;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).email("test@test.com").name("Test").build();
    }

    // ── createOrUpdate ────────────────────────────────────────────────────

    @Test
    void createOrUpdate_createsNew_whenNoBudgetExistsForSlot() {
        var request = new BudgetRequest("food", new BigDecimal("300"), 4, 2026);
        var saved   = Budget.builder().id(1L).user(user).category("food")
                        .limitAmount(request.limitAmount()).month(4).year(2026).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        // No existing budget for this slot
        when(budgetRepository.findByUserIdAndCategoryIgnoreCaseAndMonthAndYear(
            1L, "food", 4, 2026)).thenReturn(Optional.empty());
        when(budgetRepository.save(any())).thenReturn(saved);

        var response = budgetService.createOrUpdate(1L, request);

        assertThat(response.category()).isEqualTo("food");
        assertThat(response.limitAmount()).isEqualByComparingTo("300");
        verify(budgetRepository).save(any(Budget.class));
    }

    @Test
    void createOrUpdate_updatesExisting_whenBudgetAlreadyExists() {
        var request  = new BudgetRequest("food", new BigDecimal("400"), 4, 2026);
        var existing = Budget.builder().id(5L).user(user).category("food")
                        .limitAmount(new BigDecimal("300")).month(4).year(2026).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        // Existing budget found
        when(budgetRepository.findByUserIdAndCategoryIgnoreCaseAndMonthAndYear(
            1L, "food", 4, 2026)).thenReturn(Optional.of(existing));
        when(budgetRepository.save(any())).thenReturn(existing);

        budgetService.createOrUpdate(1L, request);

        // The existing entity's limit should be updated before save
        assertThat(existing.getLimitAmount()).isEqualByComparingTo("400");
        // Same entity saved — not a new one
        verify(budgetRepository).save(existing);
    }

    // ── getAlerts ─────────────────────────────────────────────────────────

    @Test
    void getAlerts_flagsOverBudget_whenSpentExceedsLimit() {
        var budget = Budget.builder().id(1L).user(user).category("food")
                        .limitAmount(new BigDecimal("250")).month(4).year(2026).build();

        when(budgetRepository.findByUserIdAndMonthAndYear(1L, 4, 2026))
            .thenReturn(List.of(budget));
        // Actual spend is 300 — over the 250 limit
        when(transactionRepository.sumExpensesByCategoryAndMonth(1L, "food", 4, 2026))
            .thenReturn(new BigDecimal("300"));

        var result = budgetService.getAlerts(1L, 4, 2026);

        assertThat(result.alerts()).hasSize(1);
        var alert = result.alerts().get(0);
        assertThat(alert.overBudget()).isTrue();
        assertThat(alert.spent()).isEqualByComparingTo("300");
        assertThat(alert.remaining()).isEqualByComparingTo("-50");    // 250 - 300
        assertThat(alert.percentUsed()).isGreaterThan(100.0);
    }

    @Test
    void getAlerts_doesNotFlag_whenUnderBudget() {
        var budget = Budget.builder().id(1L).user(user).category("rent")
                        .limitAmount(new BigDecimal("1200")).month(4).year(2026).build();

        when(budgetRepository.findByUserIdAndMonthAndYear(1L, 4, 2026))
            .thenReturn(List.of(budget));
        when(transactionRepository.sumExpensesByCategoryAndMonth(1L, "rent", 4, 2026))
            .thenReturn(new BigDecimal("1000"));

        var result = budgetService.getAlerts(1L, 4, 2026);

        var alert = result.alerts().get(0);
        assertThat(alert.overBudget()).isFalse();
        assertThat(alert.remaining()).isEqualByComparingTo("200");    // 1200 - 1000
    }

    @Test
    void getAlerts_treatsNullSpend_asZero_whenNoTransactions() {
        var budget = Budget.builder().id(1L).user(user).category("transport")
                        .limitAmount(new BigDecimal("100")).month(4).year(2026).build();

        when(budgetRepository.findByUserIdAndMonthAndYear(1L, 4, 2026))
            .thenReturn(List.of(budget));
        // Repository returns null when SUM has no rows to aggregate
        when(transactionRepository.sumExpensesByCategoryAndMonth(1L, "transport", 4, 2026))
            .thenReturn(null);

        var result = budgetService.getAlerts(1L, 4, 2026);

        var alert = result.alerts().get(0);
        assertThat(alert.spent()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(alert.overBudget()).isFalse();
    }

    // ── delete ────────────────────────────────────────────────────────────

    @Test
    void delete_throws_whenBudgetBelongsToAnotherUser() {
        var otherUser = User.builder().id(99L).build();
        var budget    = Budget.builder().id(1L).user(otherUser).build();
        when(budgetRepository.findById(1L)).thenReturn(Optional.of(budget));

        assertThatThrownBy(() -> budgetService.delete(1L, 1L))
            .isInstanceOf(ResourceNotFoundException.class);

        verify(budgetRepository, never()).delete(any());
    }
}
