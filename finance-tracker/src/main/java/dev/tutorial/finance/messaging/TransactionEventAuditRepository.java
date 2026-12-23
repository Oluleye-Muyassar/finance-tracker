package dev.tutorial.finance.messaging;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface TransactionEventAuditRepository extends JpaRepository<TransactionEventAudit, UUID> { }
