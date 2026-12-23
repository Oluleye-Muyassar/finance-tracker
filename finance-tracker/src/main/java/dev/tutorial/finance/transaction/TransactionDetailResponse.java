package dev.tutorial.finance.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionDetailResponse(
    UUID id,
    BigDecimal amount,
    String currency,
    String description,
    LocalDate occurredOn,
    Instant createdAt,
    UUID categoryId,
    String categoryName
) {
    static TransactionDetailResponse from(Transaction transaction) {

        var category = transaction.getCategory();
        return new TransactionDetailResponse(
            transaction.getId(),
            transaction.getAmount(),
            transaction.getCurrency(),
            transaction.getDescription(),
            transaction.getOccurredOn(),
            transaction.getCreatedAt(),
            category == null ? null : category.getId(),
            category == null ? null : category.getName());
    }
}
