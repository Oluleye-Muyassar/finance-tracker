package dev.tutorial.finance.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.tutorial.finance.transaction.Transaction;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class TransactionMessagingTest {
    @Mock OutboxEventRepository outbox;
    @Mock TransactionEventAuditRepository audits;
    private final ObjectMapper json = new ObjectMapper();

    @Test void recordsAStableEventPayloadInTheOutbox() {
        var transaction = new Transaction("owner-123", new BigDecimal("42.50"), "NGN",
            "Transport", LocalDate.of(2026, 9, 23));
        new TransactionEventOutbox(outbox, json).recordCreated(transaction);

        var row = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(row.capture());
        var event = json.readValue(row.getValue().getPayload(), TransactionCreatedEvent.class);
        assertThat(event.transactionId()).isEqualTo(transaction.getId());
        assertThat(event.ownerId()).isEqualTo("owner-123");
        assertThat(event.amount()).isEqualByComparingTo("42.50");
    }

    @Test void consumerIgnoresAnAlreadyProcessedDelivery() {
        var event = new TransactionCreatedEvent(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
            "owner-123", new BigDecimal("42.50"), "NGN", LocalDate.now(), java.time.Instant.now());
        when(audits.existsById(event.eventId())).thenReturn(true);

        new TransactionCreatedConsumer(audits, json).consume(json.writeValueAsString(event));

        verify(audits, never()).save(any());
    }
}
