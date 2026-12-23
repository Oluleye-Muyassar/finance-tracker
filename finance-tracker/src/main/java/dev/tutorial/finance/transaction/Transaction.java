package dev.tutorial.finance.transaction;

import dev.tutorial.finance.category.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "transactions")
public class Transaction implements Persistable<UUID> {
    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String ownerId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 240)
    private String description;

    @Column(nullable = false)
    private LocalDate occurredOn;

    @Column(nullable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    protected Transaction() { }

    public Transaction(String ownerId, BigDecimal amount, String currency,
                       String description, LocalDate occurredOn) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.occurredOn = occurredOn;
        this.createdAt = Instant.now();
    }

    public void assignCategory(Category category) {
        this.category = category;
    }

    public UUID getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getDescription() { return description; }
    public LocalDate getOccurredOn() { return occurredOn; }
    public Instant getCreatedAt() { return createdAt; }
    public Category getCategory() { return category; }

    @Transient
    private boolean newEntity = true;

    @Override
    public boolean isNew() { return newEntity; }

    @PostPersist
    @PostLoad
    void markNotNew() { this.newEntity = false; }
}
