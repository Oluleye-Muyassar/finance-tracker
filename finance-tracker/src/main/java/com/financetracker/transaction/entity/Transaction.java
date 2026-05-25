package com.financetracker.transaction.entity;

import com.financetracker.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * TUTORIAL: Transaction Entity — Key Design Decisions
 * -----------------------------------------------------
 * Maps to the "transactions" table (V2__create_transactions.sql).
 *
 * @ManyToOne — the relationship between Transaction and User.
 *   "Many transactions belong to one user."
 *   @JoinColumn(name = "user_id") — the FK column lives in the transactions table.
 *   FetchType.LAZY — the User is NOT loaded from the DB when we load a Transaction.
 *     It's only fetched if code explicitly calls transaction.getUser().
 *     WHY LAZY? Each transaction list query could otherwise trigger N additional
 *     SELECT queries to load the user for each transaction — the "N+1 problem".
 *     Lazy loading avoids this. We only need the user's ID for ownership checks,
 *     and we get that via the FK column without loading the full entity.
 *
 * BigDecimal for amount — NEVER use float or double for money.
 *   Floating-point arithmetic is IMPRECISE in binary:
 *     0.1 + 0.2 == 0.30000000000000004  (not 0.3!)
 *   BigDecimal provides exact decimal arithmetic.
 *   precision=12, scale=2 → up to 9,999,999,999.99
 *
 * @Enumerated(EnumType.STRING):
 *   Stores "INCOME" or "EXPENSE" as a VARCHAR.
 *   NEVER use ORDINAL (stores 0/1) — reordering enum breaks existing data.
 *
 * category stored lowercase:
 *   TransactionService normalises category to lowercase before saving:
 *   "Food", "FOOD", "  food  " all become "food".
 *   Consistent normalisation ensures category grouping in reports works correctly.
 *
 * LocalDate (not LocalDateTime) for date:
 *   Transactions represent "a day" not "an exact moment".
 *   LocalDate has no time component — cleaner, no timezone confusion.
 */
@Entity
@Table(name = "transactions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Transaction {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    /** Stored lowercase. Normalised by TransactionService before save. */
    @Column(nullable = false)
    private String category;

    /** Optional free-text note. May be null — no @Column(nullable=false). */
    private String description;

    @Column(nullable = false)
    private LocalDate date;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
