package dev.tutorial.finance.messaging;

import dev.tutorial.finance.transaction.Transaction;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class TransactionEventOutbox {
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;

    TransactionEventOutbox(OutboxEventRepository outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void recordCreated(Transaction transaction) {
        var eventId = UUID.randomUUID();
        var now = Instant.now();

        var event = new TransactionCreatedEvent(
            eventId,
            transaction.getId(),
            transaction.getOwnerId(),
            transaction.getAmount(),
            transaction.getCurrency(),
            transaction.getOccurredOn(),
            now);

        var payload = json.writeValueAsString(event);

        outbox.save(new OutboxEvent(
            eventId, transaction.getId(), "TransactionCreated", payload, now));
    }
}
