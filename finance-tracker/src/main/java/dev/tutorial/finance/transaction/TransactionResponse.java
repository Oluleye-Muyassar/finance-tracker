package dev.tutorial.finance.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponse(
    UUID id,
    BigDecimal amount,
    String currency,
    String description,
    LocalDate occurredOn,
    Instant createdAt,
    UUID categoryId
) {

    static TransactionResponse from(Transaction transaction) {

        var category = transaction.getCategory();
        return new TransactionResponse(
            transaction.getId(),
            transaction.getAmount(),
            transaction.getCurrency(),
            transaction.getDescription(),
            transaction.getOccurredOn(),
            transaction.getCreatedAt(),
            category == null ? null : category.getId());
    }
}
