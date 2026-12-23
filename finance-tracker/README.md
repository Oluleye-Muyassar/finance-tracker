# Finance Tracker API — standalone JWT tutorial

A runnable Spring Boot REST API tutorial. Authentication is API-only: register or login with username/password JSON, receive JWT and refresh tokens, then use the JWT as a bearer token. No frontend or external identity server is required.

## New here? Start with these

1. `docs/READ-ME-FIRST-plain-english.md` — the friendly guide: what matters, what to skip at first, a study plan with checkpoints, and fixes for common errors.
2. `requests.http` — run the whole API step by step from IntelliJ (green arrows), including experiments that are meant to fail.
3. Look for the **IN PLAIN WORDS** box at the top of each main Java class. It is tagged **CORE** (learn first) or **EXTRA** (come back later).

## What it teaches

- Java 25, Spring Boot 4.1.1, Spring Security 7.1.1, REST, validation, and package by feature.
- Local username/password registration and login, BCrypt, HS256 JWTs, issuer/expiration validation, roles, opaque refresh tokens, hashing, rotation, and replay prevention.
- PostgreSQL, Flyway, JPA, LAZY relationships, JOIN FETCH, Specifications, projections, owner isolation, Caffeine, and optional Redis.
- RabbitMQ exchanges/queues, confirms, retries, dead letters, transactional outbox, and idempotent consumption.
- Bucket4j, AOP, Micrometer, Actuator, Prometheus, structured logs, OpenAPI, Docker, Testcontainers, JUnit 5, Mockito, and GitHub Actions.

## Run

Requirements: JDK 25+, Maven 3.9+, and Docker.

```bash
docker compose up -d
SPRING_PROFILES_ACTIVE=local mvn spring-boot:run
```

Infrastructure started by Compose:

- PostgreSQL: `localhost:55432`
- Redis: `localhost:6379`
- RabbitMQ: `localhost:5672`
- RabbitMQ management: `http://localhost:15672` (`finance` / `finance_local_only`)

Metrics: with the `local` profile, `curl -H 'Authorization: Bearer local-tutorial-metrics-token' http://localhost:8080/actuator/prometheus`. Elsewhere set `METRICS_TOKEN` (16+ characters); without it only `/actuator/health` is reachable.

The API runs at `http://localhost:8080`. Swagger is at `http://localhost:8080/swagger-ui/index.html`.

If an earlier edition created a different schema, reset disposable tutorial data once:

```bash
docker compose down -v
docker compose up -d
```

## First walkthrough

1. `POST /api/auth/register`:

   ```json
   {"username":"alice","password":"secure-password-123"}
   ```

2. Copy `accessToken` from the response.
3. In Swagger select **Authorize** and paste the access token.
4. Create `POST /api/categories` with `{"name":"Food"}`.
5. Create `POST /api/transactions` with `{"amount":125.00,"currency":"NGN","description":"Lunch","occurredOn":"2026-10-11","categoryId":"<id>"}`.
6. Explore list filters, detail, and totals.
7. Call `POST /api/auth/refresh` with the refresh token. Save the replacement pair; the old refresh token cannot be reused.

## Tutorial chapters

0. `docs/READ-ME-FIRST-plain-english.md` — read this first.
1. `docs/00-start-here.md` — backend foundations and the complete request flow.
2. `docs/01-security.md` — username/password, BCrypt, JWT, refresh rotation, and Spring Security.
3. `docs/02-data.md` — PostgreSQL, Flyway, JPA, queries, and caching.
4. `docs/03-operations.md` — rate limiting, AOP, metrics, logs, scaling, and deployment.
5. `docs/04-rabbitmq.md` — messaging and transactional outbox.
6. `docs/05-testing-docker-ci.md` — JUnit, Mockito, Testcontainers, Docker, and CI.
7. `docs/06-source-code-walkthrough.md` — responsibility of every source file.

## Code reading order

```text
auth/AuthController.java → AuthService.java → DatabaseUserDetailsService.java
auth/AppUser.java → RefreshToken.java → repositories
security/SecurityConfig.java → OpenApiConfig.java
transaction/Controller → Service → Repository → entities/DTOs
messaging/TransactionEventOutbox.java → OutboxRelay.java → consumer
resources/db/migration/ → tests/
```

Run `mvn verify` to compile, test, and package. PostgreSQL integration tests use Testcontainers when Docker is accessible.
