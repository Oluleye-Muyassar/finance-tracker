# 4. RabbitMQ and reliable asynchronous messaging from zero

## Why use messaging?

A normal HTTP call is synchronous: the caller waits for the operation. Messaging lets the API record an event and continue while another component processes it later. This reduces request latency and decouples producers from consumers.

Useful examples include notifications, audit pipelines, analytics, fraud checks, and integration with other services. Messaging adds distributed-system complexity, so use it when asynchronous decoupling is valuable.

## RabbitMQ vocabulary

A **producer** publishes a message. Here, `OutboxRelay` is the producer.

An **exchange** receives published messages and applies routing rules. `finance.events` is a direct exchange.

A **routing key** is a label supplied during publishing. This project uses `transaction.created`.

A **binding** connects an exchange to a queue and states which routing key should match.

A **queue** stores messages until a consumer successfully handles them. `finance.transaction-created.audit` is the main queue.

A **consumer** receives messages from a queue. `TransactionCreatedConsumer` is the consumer.

An **acknowledgement** tells RabbitMQ that processing succeeded and the message may be removed.

A **negative acknowledgement/rejection** tells RabbitMQ processing failed. Configuration decides whether to retry, requeue, or dead-letter it.

A **dead-letter queue (DLQ)** holds messages that could not be processed after retry policy. Operators inspect, fix, and deliberately replay them.

## Routing in this project

```text
OutboxRelay
  -> direct exchange: finance.events
  -> routing key: transaction.created
  -> binding
  -> queue: finance.transaction-created.audit
  -> TransactionCreatedConsumer

failed after configured retries
  -> dead-letter exchange: finance.events.dlx
  -> queue: finance.transaction-created.audit.dlq
```

A direct exchange uses exact routing-key matches. Topic exchanges support patterns; fanout exchanges copy to all bound queues.

## Durable does not mean sufficient by itself

The exchange and queues are durable, so their definitions can survive broker restart. Message durability also depends on persistent message delivery and broker storage configuration. Reliability additionally requires publisher confirmation, consumer acknowledgements, retry strategy, idempotency, monitoring, and backups where appropriate.

## The dual-write problem

A naive service might:

1. insert the transaction in PostgreSQL;
2. publish to RabbitMQ.

If the database commits and RabbitMQ is down, the transaction exists but its event is lost. If publishing succeeds and the database rolls back, consumers see an event for data that does not exist. Two separate systems cannot be made atomic with a normal local database transaction.

## Transactional outbox

The outbox pattern writes the business row and a message-intent row to the same database transaction:

```text
BEGIN
  INSERT transaction
  INSERT outbox_event
COMMIT
```

Because PostgreSQL commits both or neither, the event intent cannot be lost after the business change commits. A background relay later publishes pending rows.

`TransactionEventOutbox.recordCreated` serializes a stable `TransactionCreatedEvent` instead of serializing the JPA entity. Event contracts should be deliberate, versionable, and independent of lazy proxies/internal fields.

## Relay and publisher confirms

`@Scheduled` runs `OutboxRelay.publishBatch` after a fixed delay. It locks the oldest unpublished rows, then publishes each payload.

Publisher confirms are RabbitMQ's acknowledgement to the publisher that the broker accepted a message. `waitForConfirmsOrDie` throws if confirmation fails or times out. Only after confirmation does the relay set `publishedAt`.

If publishing fails, the row remains pending and a later scheduled run retries it. `attempts` gives operators evidence of repeated failures.

## Why duplicates can still happen

Consider this crash window:

1. RabbitMQ accepts the message.
2. The process crashes before PostgreSQL commits `publishedAt`.
3. On restart, the relay sees the row as unpublished and sends it again.

This is **at-least-once delivery**: the event is not silently lost, but duplicates are possible. “Exactly once” across arbitrary distributed side effects is rarely achieved merely by changing a broker setting.

## Idempotent consumer

An operation is idempotent when repeating it produces the same meaningful outcome. Every event has a unique `eventId`. The consumer stores that ID as the audit table primary key. Before processing, it checks whether the ID already exists. A duplicate therefore does not create a second result.

The primary-key constraint is the final protection against concurrent duplicate delivery. For a side effect such as sending money, the idempotency key must protect the actual side-effect system too.

## Ordering

A queue generally preserves publish order, but concurrency, retries, multiple queues, and redelivery can change observed processing order. Do not assume global event order. If an aggregate requires order, include version numbers and design consumers to reject, delay, or reconcile out-of-order updates.

## Serialization and schema evolution

JSON is readable but still a contract. Adding an optional field is usually easier than removing or changing a field's meaning. Long-lived event systems need event versions, compatibility rules, contract tests, and possibly a schema registry.

Never place JPA entities directly on the wire. Consumers should not depend on producer persistence internals.

## Retry and dead letters

Retry helps with temporary failures such as a brief database outage. Retry does not fix invalid JSON or a permanent rule violation. Endless immediate retry creates a hot loop. After bounded attempts, move the message to a DLQ and alert operators.

A production design should define:

- maximum attempts;
- delay/backoff;
- which exceptions are retryable;
- DLQ ownership;
- inspection and replay procedure;
- metrics and alerts for queue depth and oldest message age.

## RabbitMQ UI exercise

1. Start Compose and open `http://localhost:15672`.
2. Log in with `finance` / `finance_local_only`.
3. Inspect **Exchanges** and open `finance.events`.
4. Inspect **Queues** and open `finance.transaction-created.audit`.
5. Create a transaction through Swagger.
6. Observe outbox and audit rows in PostgreSQL.
7. Stop RabbitMQ, create another transaction, and verify the API/database commit still succeeds.
8. Restart RabbitMQ and wait for the relay to publish the pending event.
9. Publish invalid JSON manually and observe retries/dead-letter behavior.

## Production concerns

- Use TLS and unique least-privilege credentials.
- Use a highly available RabbitMQ setup appropriate to durability needs.
- Monitor connection failures, unconfirmed publishes, queue depth, consumer rate, redeliveries, DLQ size, and outbox backlog.
- Avoid huge messages; store large content elsewhere and send a reference.
- Set message retention and queue limits deliberately.
- Plan broker upgrades, backups, disaster recovery, and credential rotation.

## File reading order

1. `RabbitMessagingConfig.java`
2. `TransactionCreatedEvent.java`
3. `TransactionEventOutbox.java`
4. `OutboxEvent.java`
5. `OutboxEventRepository.java`
6. `OutboxRelay.java`
7. `TransactionCreatedConsumer.java`
8. `TransactionEventAudit.java`
9. `V4__transaction_events.sql`
10. `TransactionMessagingTest.java`
