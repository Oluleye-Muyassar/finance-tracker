package com.financetracker.budget.repository;

import com.financetracker.budget.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/**
 * TUTORIAL: Derived Queries with Multiple Criteria
 * -------------------------------------------------
 * All three methods use Spring Data's derived query naming convention.
 * No @Query annotation needed — Spring reads the method name and generates SQL.
 *
 * findByUserIdAndMonthAndYear:
 *   → SELECT * FROM budgets WHERE user_id = ? AND month = ? AND year = ?
 *   Returns all budgets for a user in a specific month.
 *   Used by BudgetService.getAlerts() to find which budgets to check.
 *
 * findByUserIdAndCategoryIgnoreCaseAndMonthAndYear:
 *   → SELECT * FROM budgets WHERE user_id = ? AND LOWER(category) = LOWER(?) AND month = ? AND year = ?
 *   The "IgnoreCase" keyword makes Spring add LOWER() to both sides.
 *   Returns Optional<Budget> — used by the UPSERT logic in BudgetService.
 *   If present → update existing. If empty → create new.
 *
 * findByUserId:
 *   → SELECT * FROM budgets WHERE user_id = ?
 *   Returns all budgets for a user across all months/years.
 *   Used by BudgetService.findAll() for the "list my budgets" endpoint.
 */
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdAndMonthAndYear(Long userId, int month, int year);

    Optional<Budget> findByUserIdAndCategoryIgnoreCaseAndMonthAndYear(
        Long userId, String category, int month, int year);

    List<Budget> findByUserId(Long userId);
}
