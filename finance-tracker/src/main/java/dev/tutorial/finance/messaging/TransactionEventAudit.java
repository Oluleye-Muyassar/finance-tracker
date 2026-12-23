package dev.tutorial.finance.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "transaction_event_audit")
public class TransactionEventAudit implements Persistable<UUID> {
    @Id
    private UUID eventId;

    @Column(nullable = false)
    private UUID transactionId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(nullable = false)
    private Instant receivedAt;

    protected TransactionEventAudit() { }

    @Override
    public UUID getId() { return eventId; }

    TransactionEventAudit(UUID eventId, UUID transactionId, String eventType) {
        this.eventId = eventId;
        this.transactionId = transactionId;
        this.eventType = eventType;
        this.receivedAt = Instant.now();
    }

    @Transient
    private boolean newEntity = true;

    @Override
    public boolean isNew() { return newEntity; }

    @PostPersist
    @PostLoad
    void markNotNew() { this.newEntity = false; }
}
