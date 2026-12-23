# 6. Source file walkthrough

## Application and authentication

- **`FinanceTrackerApplication`** starts Spring, component scanning, caching, and scheduling.
- **`AuthController`** exposes public register, login, and refresh JSON endpoints and validates their bodies.
- **`AuthService`** hashes passwords, delegates login verification, signs 15-minute JWTs, creates 30-day random refresh tokens, stores refresh hashes, and performs one-use rotation.
- **`AppUser`** maps local username, BCrypt hash, role, and creation time to `app_users`.
- **`AppUserRepository`** provides CRUD and generated username lookup.
- **`DatabaseUserDetailsService`** adapts `AppUser` to Spring Security's `UserDetailsService` contract.
- **`RefreshToken`** stores hashed opaque-token state, expiry, and revocation time.
- **`RefreshTokenRepository`** locks token rows during rotation to prevent concurrent reuse.
- **`SecurityConfig`** creates BCrypt, AuthenticationManager, JWT encoder/decoder, route rules, stateless bearer authentication, and CORS.
- **`OpenApiConfig`** adds Swagger's bearer-token authorization box.

## Categories and transactions

- **`Category`** is an owner-scoped JPA entity.
- **`CategoryRepository`** generates owner-filtered queries from method names.
- **`CategoryController`** validates input, gets owner from signed JWT identity, and maps duplicate names to 409.
- **`CreateTransactionRequest`** is immutable validated input without an owner field.
- **`Transaction`** maps exact money, dates, owner, and a LAZY category relationship.
- **`TransactionController`** translates HTTP input to service calls. Its list endpoint calls `search`, not `list`.
- **`TransactionService`** owns database transactions, category ownership, Specifications, caching, and outbox recording.
- **`TransactionRepository`** demonstrates derived queries, JPQL, JOIN FETCH, projections, Specifications, and paging.
- **Response records** separate the public JSON contract from persistence entities.

## Messaging

- **`RabbitMessagingConfig`** declares exchanges, queues, bindings, routing keys, and dead-letter infrastructure.
- **`TransactionCreatedEvent`** is the immutable JSON message contract.
- **`TransactionEventOutbox`** stores message intent in the transaction-creation database transaction.
- **`OutboxEvent`** tracks pending/published message state.
- **`OutboxEventRepository`** locks batches against concurrent relays.
- **`OutboxRelay`** publishes pending messages and waits for broker confirmation.
- **`TransactionCreatedConsumer`** processes at-least-once messages idempotently.
- **`TransactionEventAudit`** uses event ID uniqueness to prevent duplicate results.

## Operations, configuration, and tests

- **`TransactionWriteRateLimitFilter`** applies Bucket4j before write requests reach controllers.
- **`ServiceMetricsAspect`** times service methods through Spring AOP and Micrometer.
- **`ApiErrorHandler`** maps validation failures and `ResponseStatusException` reasons to standard HTTP Problem Details.
- **`application.yml`** configures database, JWT secret/issuer, RabbitMQ, cache, metrics, logs, and CORS.
- **`application-local.yml`** supplies disposable local database and JWT settings.
- **`application-redis.yml`** switches Spring Cache from Caffeine to Redis.
- **Flyway V1–V4** create the complete schema in version order.
- **`RefreshTokenCleanup`** deletes expired refresh-token rows nightly; `OutboxRelay.purgePublished` does the same for published outbox rows older than a week.
- **`TransactionServiceTest`** tests business logic with mocks, including the sort whitelist.
- **`AuthPasswordValidationTest`**, **`CreateTransactionRequestValidationTest`** and **`OutboxRelayTest`** cover credential rules, request validation and relay retry behaviour.
- **`TransactionMessagingTest`** tests outbox/consumer behavior.
- **`FinanceTrackerIntegrationTest`** uses real PostgreSQL, Flyway, token issuance, refresh rotation, HTTP security, and owner isolation.
