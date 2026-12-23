# 3. Production tooling: validation, rate limits, AOP, metrics, logs, and deployment

## Validation and error handling

Validation rejects malformed input at the boundary. It improves API feedback but does not replace business rules or database constraints. `ApiErrorHandler` uses `@RestControllerAdvice` to handle controller exceptions globally and returns `ProblemDetail`, the standard HTTP problem format.

Keep error responses useful without exposing stack traces, SQL, secrets, or internal class names.

## Rate limiting with Bucket4j

A token bucket has a capacity and refill rule. This project gives each remote address 30 transaction-write tokens per minute. A request consumes one. With no token available, the filter returns `429` plus `Retry-After`.

`OncePerRequestFilter` runs once in the servlet filter chain. `shouldNotFilter` restricts this filter to `POST /api/transactions`. Caffeine stores address-to-bucket mappings with a size bound and idle expiration.

Limitations:

- each application instance owns a separate bucket;
- source IP may represent many users behind NAT;
- proxy headers are unsafe unless a trusted proxy sanitizes them;
- attackers can distribute requests across addresses;
- registration/login endpoints need their own stricter brute-force controls;
- Spring Boot runs plain filter beans after Spring Security's chain, so a request without a valid JWT is answered `401` before it reaches this limiter and never consumes a token.

A clustered system normally uses a shared Redis-backed limiter or an API gateway, and may key limits by both verified user and trusted network identity.

## AOP

Cross-cutting concerns affect many business methods: timing, tracing, authorization, and transactions. Spring AOP creates a proxy around matching beans. `@Around` advice runs before and after the target invocation. `call.proceed()` executes the original method.

The pointcut:

```text
execution(* dev.tutorial.finance..*Service.*(..))
```

matches methods on classes whose names end in `Service` beneath the application package. The `finally` block records timing even when the method throws.

Proxy limitations matter: private methods and self-invocation usually do not cross the proxy. Broad pointcuts can also add overhead or high-cardinality metrics.

## Micrometer

Micrometer is an instrumentation facade. Code records counters, gauges, and timers through a common API; a registry exports them to a monitoring system. `Timer.Sample` records start time and then writes `service.operation.duration` with an operation tag.

Tags create metric dimensions. Never put user IDs, transaction IDs, or unbounded values into tags because the number of time series can explode.

## Actuator and Prometheus

Actuator exposes application health and management information. The local profile exposes health, info, and Prometheus. Prometheus scrapes `/actuator/prometheus` and stores time series.

Because anyone can register an account, a normal user JWT must not unlock metrics. `SecurityConfig` therefore has a separate chain for `/actuator/**`: `/actuator/health` is public, everything else requires `Authorization: Bearer <METRICS_TOKEN>` (compared in constant time). With no token configured, those endpoints refuse everyone. Prometheus sends it with `authorization: {type: Bearer, credentials: <token>}` in its scrape config. The local profile uses the disposable value `local-tutorial-metrics-token`. Dashboards visualize them; alert rules notify operators.

A liveness check asks whether the process should be restarted. A readiness check asks whether it should receive traffic. Dependency failures require deliberate decisions: marking every temporary dependency failure as not live can create restart loops.

## Structured logging

Structured JSON logs encode timestamp, level, logger, message, exception, and contextual fields as machine-readable JSON. A log platform can search and aggregate fields reliably.

Logs are event records, metrics are numeric trends, and traces follow work across services. Production observability typically uses all three. Do not log passwords, tokens, payment details, or sensitive personal data.

## CORS

CORS is a browser policy controlling which frontend origins may call an API. It is not authentication. Non-browser clients are not stopped by CORS. `APP_CORS_ORIGINS` must explicitly list trusted frontend origins.

Spring CORS origins control which separate browser frontends may call the Finance API.

## Configuration and secrets

Spring resolves environment placeholders such as `${DB_URL}`. Local defaults make the tutorial easy to run. Production values should come from a secret manager or protected platform configuration, with separate credentials for each environment.

Never commit production passwords, refresh tokens, private keys, or database dumps. JWT signing secrets belong in a protected secret manager.

## Horizontal and vertical scaling

Vertical scaling gives one instance more CPU or memory. Horizontal scaling adds instances. Stateless bearer-token authentication supports horizontal scaling because requests do not require an in-memory application session.

Shared PostgreSQL, Redis, RabbitMQ, rate limits, migrations, and scheduled relay locking require cluster-aware design. Scaling application pods alone does not automatically scale dependencies.

## Delivery versus deployment

CI builds and verifies an artifact. Delivery publishes a deployable image. Deployment runs it in an environment. A robust deployment also needs:

- HTTPS and DNS;
- managed database, RabbitMQ, Redis, and JWT credentials;
- persistent databases and tested backups;
- migration strategy;
- health probes and resource limits;
- logs, metrics, traces, dashboards, and alerts;
- vulnerability scanning and dependency updates;
- rollback or roll-forward procedure.

## Exercises

1. Exhaust the write limit and inspect 429.
2. Add a counter for created transactions with only currency as a bounded tag.
3. Measure a deliberately slow service call.
4. Add correlation IDs to logs without accepting an unsanitized value.
5. Explain which components must be shared when running three API replicas.
