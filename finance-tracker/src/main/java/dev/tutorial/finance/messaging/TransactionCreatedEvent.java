package dev.tutorial.finance.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionCreatedEvent(
    UUID eventId,
    UUID transactionId,
    String ownerId,
    BigDecimal amount,
    String currency,
    LocalDate occurredOn,
    Instant occurredAt
) { }
