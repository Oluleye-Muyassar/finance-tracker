# Review fixes

Not compiled or run when these were made (no Maven access). Run `mvn verify` first.

| # | Fix | Where |
|---|-----|-------|
| 1 | Restored tests for password rules, request validation, outbox relay; added sort + metrics + 409-message tests | `src/test/**` |
| 2 | Actuator (except health) needs `Authorization: Bearer <METRICS_TOKEN>`; a user JWT no longer unlocks metrics | `SecurityConfig`, `application*.yml`, `compose.yaml` |
| 3 | Sort whitelist (400 on unknown field), newest-first default, `id` tiebreak | `TransactionService.stable` |
| 4 | Password capped at 72 bytes (400 on register, 401 on login) | `AuthController`, `AuthService` |
| 5 | `Locale.ROOT` username normalisation, one shared method | `AuthService`, `DatabaseUserDetailsService` |
| 6 | `ResponseStatusException` reasons returned as ProblemDetail | `ApiErrorHandler` |
| 7 | Dockerfile uses a BuildKit Maven cache mount; misleading comment fixed | `Dockerfile` |
| 8 | Redis cache TTL 5m | `application-redis.yml` |
| 9 | Rate-limit comment/docs corrected (runs after Spring Security) | `TransactionWriteRateLimitFilter`, docs |
| 10 | `Persistable` on UUID-assigned entities: no SELECT before INSERT | 6 entities |
| 11 | Nightly purge of expired refresh tokens and week-old published outbox rows | `RefreshTokenCleanup`, `OutboxRelay` |

Left alone: `Page` JSON serialization warning (the fix can disable the page-size cap), relay holds a DB
transaction during broker I/O (documented), cache eviction is not strictly after commit (TTL bounds it).
