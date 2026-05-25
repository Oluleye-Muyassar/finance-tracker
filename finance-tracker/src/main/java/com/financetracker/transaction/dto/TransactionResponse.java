package com.financetracker.transaction.dto;

import com.financetracker.transaction.entity.Transaction;
import com.financetracker.transaction.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * TUTORIAL: The Static Factory Pattern for DTO Mapping
 * ------------------------------------------------------
 * We never return the Transaction entity directly from a controller because:
 *
 *   1. The entity has a lazy-loaded User field (@ManyToOne LAZY).
 *      Jackson would try to serialise it → triggers a DB query AFTER the
 *      Hibernate session is closed → LazyInitializationException.
 *
 *   2. It would expose user.password (the BCrypt hash) in the response.
 *
 *   3. The API shape should be stable even if the internal entity changes.
 *
 * STATIC FACTORY METHOD from(Transaction t):
 *   This is the Mapper Pattern — converting from the internal representation
 *   (entity) to the external representation (DTO).
 *   Keeping the mapping logic ON the DTO (not in the service or a separate mapper class)
 *   is clean for simple mappings. For complex mappings, use MapStruct.
 *
 * Usage: TransactionResponse.from(savedTransaction)
 *   Called in TransactionService after every save/fetch operation.
 */
public record TransactionResponse(
    Long            id,
    BigDecimal      amount,
    TransactionType type,
    String          category,
    String          description,
    LocalDate       date,
    LocalDateTime   createdAt
) {
    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(
            t.getId(), t.getAmount(), t.getType(),
            t.getCategory(), t.getDescription(),
            t.getDate(), t.getCreatedAt()
        );
    }
}
