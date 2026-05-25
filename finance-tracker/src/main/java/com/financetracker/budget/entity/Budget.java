package com.financetracker.budget.entity;

import com.financetracker.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * TUTORIAL: Budget Entity
 * ------------------------
 * Represents a monthly spending limit for one category.
 * Maps to the "budgets" table (V4__create_budgets.sql).
 *
 * The DB has a UNIQUE constraint on (user_id, category, month, year) —
 * enforcing that a user can only have ONE budget per category per month.
 * BudgetService implements this as an UPSERT: if a budget already exists
 * for that slot, update it; otherwise create a new one.
 *
 * WHY UPSERT INSTEAD OF SEPARATE CREATE/UPDATE ENDPOINTS?
 *   From the user's perspective, setting a food budget for April is a
 *   single action — they don't care whether it's a create or an update.
 *   One endpoint (POST /budgets) handles both cases transparently.
 *   The DB UNIQUE constraint prevents duplicates as a final safety net.
 *
 * RELATIONSHIP TO TRANSACTIONS:
 *   Budget doesn't have a direct JPA relationship to Transaction.
 *   Instead, BudgetService queries TransactionRepository.sumExpensesByCategoryAndMonth()
 *   to compute actual spend at alert-check time. This avoids a complex join
 *   and keeps the entities decoupled.
 */
@Entity
@Table(name = "budgets")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Budget {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Stored lowercase — normalised by BudgetService before save. */
    @Column(nullable = false)
    private String category;

    /** The maximum the user wants to spend on this category this month. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal limitAmount;

    /** 1-12. Combined with year and category to identify this budget uniquely. */
    @Column(nullable = false)
    private int month;

    @Column(nullable = false)
    private int year;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
