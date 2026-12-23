package dev.tutorial.finance.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class TransactionCreatedConsumer {
    private final TransactionEventAuditRepository audits;
    private final ObjectMapper json;

    TransactionCreatedConsumer(TransactionEventAuditRepository audits, ObjectMapper json) {
        this.audits = audits;
        this.json = json;
    }

    @RabbitListener(queues = RabbitMessagingConfig.TRANSACTION_QUEUE)

    @Transactional
    public void consume(String payload) {

        var event = json.readValue(payload, TransactionCreatedEvent.class);

        if (!audits.existsById(event.eventId())) {
            audits.save(new TransactionEventAudit(
                event.eventId(), event.transactionId(), "TransactionCreated"));
        }

    }
}
