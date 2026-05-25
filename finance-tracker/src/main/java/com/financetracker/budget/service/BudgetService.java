package com.financetracker.budget.service;

import com.financetracker.budget.dto.*;
import com.financetracker.budget.entity.Budget;
import com.financetracker.budget.repository.BudgetRepository;
import com.financetracker.exception.ResourceNotFoundException;
import com.financetracker.transaction.repository.TransactionRepository;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * TUTORIAL: Budget Service — Upsert Pattern and Alert Computation
 * ---------------------------------------------------------------
 *
 * UPSERT in createOrUpdate():
 *   Upsert = "Update if exists, Insert if not."
 *   We look up the budget by (userId, category, month, year).
 *   If found → update the limitAmount.
 *   If not found → .orElseGet() builds a NEW Budget using Builder pattern.
 *   Either way, we call save() — Hibernate inserts or updates based on whether
 *   the entity has an ID set.
 *
 *   This gives the API a clean single endpoint (POST /budgets) that handles
 *   both creation and update transparently. No need for a separate PUT endpoint.
 *
 * ALERT COMPUTATION in getAlerts():
 *   For each budget in the given month:
 *     1. Query TransactionRepository for actual expense total in that category
 *     2. Handle null (no transactions → ZERO)
 *     3. Compute: remaining = limit - spent
 *     4. Compute: percentUsed = (spent / limit) * 100
 *     5. Flag overBudget = spent >= limit
 *
 *   BigDecimal arithmetic notes:
 *     subtract()  — exact decimal subtraction (no floating-point error)
 *     divide(..., RoundingMode.HALF_UP) — avoids ArithmeticException on non-terminating decimals
 *     multiply(BigDecimal.valueOf(100)) — converts ratio to percentage
 *
 *   Guard against divide-by-zero:
 *     If limit is zero (shouldn't happen due to @Positive, but defensive):
 *     percentUsed = 100.0 (treat as fully used).
 *
 * CACHING:
 *   Budget alerts are cached because they involve TWO queries (budget + transaction sum).
 *   Evicted by @CacheEvict in TransactionService and BudgetService on any mutation.
 */
@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository      budgetRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository        userRepository;

    @Transactional
    @CacheEvict(value = "budgets", allEntries = true)
    public BudgetResponse createOrUpdate(Long userId, BudgetRequest req) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // UPSERT: find the existing budget for this slot, or prepare a new one
        Budget budget = budgetRepository
            .findByUserIdAndCategoryIgnoreCaseAndMonthAndYear(
                userId, req.category(), req.month(), req.year())
            .orElseGet(() -> Budget.builder()
                .user(user)
                .category(req.category().toLowerCase().trim())
                .month(req.month())
                .year(req.year())
                .build());

        // Whether existing or new, set the (new) limit amount and save
        budget.setLimitAmount(req.limitAmount());
        return BudgetResponse.from(budgetRepository.save(budget));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "budgets", key = "#userId + '-all'")
    public List<BudgetResponse> findAll(Long userId) {
        return budgetRepository.findByUserId(userId)
            .stream()
            .map(BudgetResponse::from)
            .toList();  // Java 16+ — returns immutable list
    }

    @Transactional
    @CacheEvict(value = "budgets", allEntries = true)
    public void delete(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findById(budgetId)
            .filter(b -> b.getUser().getId().equals(userId))  // ownership check
            .orElseThrow(() -> new ResourceNotFoundException("Budget not found: " + budgetId));
        budgetRepository.delete(budget);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "budgets", key = "#userId + '-alerts-' + #month + '-' + #year")
    public BudgetAlertResponse getAlerts(Long userId, int month, int year) {
        List<Budget> budgets = budgetRepository.findByUserIdAndMonthAndYear(userId, month, year);

        List<BudgetAlertResponse.BudgetAlert> alerts = budgets.stream().map(b -> {
            // Query actual spend for this category + month; null if no transactions
            BigDecimal spent = transactionRepository
                .sumExpensesByCategoryAndMonth(userId, b.getCategory(), month, year);
            if (spent == null) spent = BigDecimal.ZERO;  // handle no transactions

            BigDecimal limit     = b.getLimitAmount();
            BigDecimal remaining = limit.subtract(spent);
            boolean    over      = spent.compareTo(limit) >= 0;

            // Avoid divide-by-zero; calculate percentage used
            double pct = limit.compareTo(BigDecimal.ZERO) == 0 ? 100.0
                : spent.divide(limit, 4, RoundingMode.HALF_UP)
                       .multiply(BigDecimal.valueOf(100))
                       .doubleValue();

            return new BudgetAlertResponse.BudgetAlert(
                b.getCategory(), limit, spent, remaining, over, pct);
        }).toList();

        return new BudgetAlertResponse(month, year, alerts);
    }
}
