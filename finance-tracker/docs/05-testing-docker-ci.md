# 5. Testing, Docker, and continuous integration

## Testing layers

A **unit test** creates one class and replaces its dependencies. It is fast and makes business branches easy to test. `TransactionServiceTest` mocks repositories and messaging.

An **integration test** lets several real components work together. `FinanceTrackerIntegrationTest` starts the Spring context and a real PostgreSQL container, applies Flyway, uses Hibernate, and sends MockMvc requests through Spring Security.

An **end-to-end test** starts the API and infrastructure, registers/logs in through HTTP, and uses the returned token on protected endpoints. The integration test already exercises real token issuance/validation with PostgreSQL; RabbitMQ is tested separately.

## JUnit 5

`@Test` marks a test method. Assertions state expected behavior. Each test should make one behavior clear in its name. Tests must be repeatable and independent; do not depend on execution order.

## Mockito

A mock records calls and returns values configured by the test. Use it at an actual boundary, such as a repository or broker adapter. Avoid mocking simple value objects. A test that only repeats implementation details gives little confidence.

Typical structure:

```text
Arrange: create input and configure mocks
Act:     call the method under test
Assert:  check the result, state, or important interaction
```

## Spring Security test JWTs

The integration test uses `AuthService` to issue real locally signed access/refresh tokens and sends access tokens through MockMvc. Focused security tests may still use synthetic JWTs when they need only authorization behavior.

## Testcontainers

Testcontainers uses Docker to start disposable infrastructure. The PostgreSQL test container provides a JDBC URL, username, and password through `@DynamicPropertySource`. Spring then runs Flyway and Hibernate against that database. `disabledWithoutDocker = true` skips these tests when Docker is unavailable.

A real PostgreSQL test catches differences that an in-memory database may hide: SQL syntax, column types, constraints, locking, and transaction behavior.

## Dockerfile stages

The build stage contains Maven and a JDK and creates the JAR. The runtime stage needs only a Java runtime and the JAR. Multi-stage builds keep compilers and Maven caches out of the final image. Running as a non-root user reduces the effect of a container escape or application vulnerability.

## Compose networking

Compose creates a private network. Within that network, `postgres:5432` means the PostgreSQL service. From your laptop, its published address is `localhost:55432`. `localhost` inside the API container means the API container itself, which is why internal service names matter.

The API container receives `JWT_SECRET` from environment configuration. Every horizontally scaled API instance must use the same active signing secret or tokens issued by one instance will fail on another.

## CI workflow

A typical pipeline performs these steps:

1. Check out the exact Git commit.
2. Install the required JDK.
3. Restore dependency caches where safe.
4. Run `mvn verify`.
5. Build the Docker image.
6. Publish reports or artifacts.
7. For version tags, authenticate to a registry and push an immutable tag.

CI proves the repository builds from a clean machine. It cannot replace production monitoring, backups, migration rehearsals, security review, or rollback planning.

## Exercises

1. Add a service test for a category belonging to another user.
2. Add an HTTP test proving `ROLE_ADMIN` without `ROLE_USER` receives 403.
3. Add a PostgreSQL integration test for the unique category constraint.
4. Break a Flyway migration intentionally and inspect the startup failure, then restore it.
5. Inspect the Docker image layers and identify which stage produced each file.
