# Finance Tracker

Finance Tracker is a REST API for managing personal financial transactions. Users can register and authenticate, organize transactions by category, review transaction totals, and access their own data through authenticated endpoints.

## Features

- Username and password authentication with BCrypt-protected passwords
- Short-lived JWT access tokens and rotating refresh tokens
- Owner-scoped categories and transactions
- Transaction filtering, pagination, sorting, details, and totals by currency
- PostgreSQL persistence and versioned Flyway database migrations
- Optional Redis caching
- RabbitMQ transaction events delivered through a transactional outbox
- Request validation, rate limiting, service metrics, and secured Actuator endpoints
- OpenAPI documentation and Swagger UI

## Technology

- Java 25 and Spring Boot 4.1.1
- Spring Security, Spring Data JPA, and Hibernate
- PostgreSQL, Flyway, Redis, and RabbitMQ
- Micrometer, Prometheus, and Bucket4j
- Maven, Docker Compose, JUnit 5, Mockito, and Testcontainers

## Requirements

- JDK 25 or later
- Maven 3.9 or later
- Docker with Docker Compose

## Run locally

Start the supporting services:

```bash
docker compose up -d
```

Run the API with the local profile:

```bash
SPRING_PROFILES_ACTIVE=local mvn spring-boot:run
```

The API is available at `http://localhost:8080`. Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`.

Compose starts PostgreSQL on port `55432`, Redis on `6379`, and RabbitMQ on `5672`. RabbitMQ management is available at `http://localhost:15672` with the local Compose credentials `finance` / `finance_local_only`.

## Configuration

The application uses environment variables for database, JWT, Redis, RabbitMQ, CORS, and metrics settings. See `src/main/resources/application.yml` and the profile-specific configuration files for supported properties. Do not use local development credentials or signing keys in production.

## API areas

- `/api/auth`: registration, login, and refresh-token operations
- `/api/categories`: create and list the authenticated user's categories
- `/api/transactions`: create, list, filter, inspect, and summarize transactions
- `/actuator`: health and operational metrics, protected according to application configuration
- `/v3/api-docs`: OpenAPI specification

## Build and tests

Run the test suite:

```bash
mvn test
```

Build and package the application:

```bash
mvn verify
```

PostgreSQL integration tests use Testcontainers and require Docker to be available.
