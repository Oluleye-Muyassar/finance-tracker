# 2. PostgreSQL, Flyway, JPA, queries, and caching

## Relational foundations

A table contains rows and typed columns. A **primary key** uniquely identifies a row. A **foreign key** requires a referenced row to exist. A **unique constraint** prevents duplicates. A **check constraint** enforces a rule such as `amount > 0`. An **index** is an additional search structure that speeds selected reads while costing storage and write work.

`transactions.owner_id` stores the local user UUID from JWT `sub`. It is first in `idx_transactions_owner_date` because almost every transaction query filters by owner. This supports both isolation and useful query plans.

## Flyway migrations

Flyway scans `db/migration` for names such as `V1__create_transactions.sql`. It creates a schema history table, applies missing versions in order, and records checksums. Hibernate uses `ddl-auto: validate`: it verifies that entities match the schema but does not create production tables itself.

Use this workflow for schema changes:

1. Change the domain design.
2. Add a new migration, such as `V5__add_transaction_notes.sql`.
3. Update the entity and DTOs.
4. Run integration tests against an empty database.
5. Test upgrading a database containing old data.

Do not edit a migration that has run in a shared environment; its checksum will differ.

## Entity mapping

`@Entity` tells JPA that a class has persistent identity. `@Table` supplies the database table name. `@Id` marks the primary key. `@Column` supplies nullability, length, precision, and column details. These annotations guide mapping; database migrations remain the final schema authority.

Entities are mutable objects tracked by a persistence context. DTO records are API values. Returning entities directly can leak fields, trigger lazy loading during JSON serialization, and tie the external contract to the schema. This project maps entities to explicit responses.

## Repository hierarchy

`JpaRepository<Transaction, UUID>` contributes CRUD, paging, flushing, and query-by-method-name support. `JpaSpecificationExecutor<Transaction>` contributes dynamic queries built from Specifications.

Spring generates an implementation at startup. The method name:

```java
findByOwnerId(String ownerId, Pageable pageable)
```

is parsed into a query predicate and paging instructions. A repository interface is a persistence boundary, not merely a collection.

## Transactions and the persistence context

`@Transactional` begins a database transaction through a Spring proxy. Within it, Hibernate maintains a persistence context, also called the first-level cache. Each database identity maps to one managed Java object. Changes to managed entities are detected and flushed as SQL near commit.

`readOnly = true` communicates read intent and lets frameworks optimize behavior. It is not a security control.

The create method saves a transaction and an outbox row in one transaction. Either both commit or both roll back. This atomicity is the basis of the outbox pattern.

A common trap is self-invocation: calling one `@Transactional` method from another method on the same object can bypass the Spring proxy. Learn where proxies sit.

## Relationships, LAZY, and EAGER

A transaction may reference a category with `@ManyToOne`. The foreign key lives in `transactions.category_id`.

`FetchType.LAZY` means Hibernate can initially represent the category with a proxy and load it when accessed. `EAGER` requests the relationship immediately. EAGER often loads data that an endpoint does not need and can create surprising query patterns. LAZY is a safer default when each use case chooses what to fetch.

Lazy loading requires an open persistence context. Because `open-in-view` is false, mapping that touches a lazy relation should occur inside the service transaction or use a query that fetches it.

## The N+1 problem

Imagine loading 20 transactions with one query, then accessing each category. Hibernate might issue one initial query plus 20 category queries: N+1. The number of SQL statements grows with the result size.

The detail repository uses:

```jpql
select t from Transaction t
left join fetch t.category
where t.id = :id and t.ownerId = :ownerId
```

`JOIN FETCH` loads the relationship in the same query for that use case. `LEFT` preserves transactions whose category is null.

Do not blindly fetch every relationship. Multiple collection fetch joins can multiply rows and break pagination. Choose fetching based on each query shape.

## JPQL

JPQL uses entity and field names, not raw table and column names. `Transaction t` refers to the Java entity. Hibernate translates JPQL into SQL for PostgreSQL.

The totals query asks PostgreSQL to group and sum:

```jpql
select t.currency as currency, sum(t.amount) as total
from Transaction t
where t.ownerId = :ownerId
group by t.currency
```

Doing aggregation in the database avoids loading every transaction into Java.

## Projections

`CurrencyTotal` is an interface projection. Its getter names match query aliases. Spring creates lightweight result objects containing only currency and total. A projection is useful when an endpoint needs a subset or aggregate instead of a full entity graph.

## Specifications

A Specification represents a predicate that can be combined with others. The search starts with the mandatory owner predicate. Optional date/category filters are joined with `and` only when supplied.

The owner predicate must never be optional. Query-level scoping protects data even when a caller guesses another UUID.

## First- and second-level Hibernate cache

The Hibernate **L1 cache** is the mandatory persistence-context cache. It lives for one EntityManager/transaction and maintains entity identity. It is not an application-wide response cache.

Hibernate **L2 cache** is optional and shared across persistence contexts. It caches entity/collection state through a provider. It introduces invalidation and consistency decisions and is not configured here.

## Spring Cache, Caffeine, and Redis

`@Cacheable` surrounds a method. On a cache hit Spring returns the stored value without executing the method. On a miss it runs the method and stores the result. `@CacheEvict` removes stale results after a change.

`totals(ownerId)` caches by owner ID. `create(ownerId, ...)` evicts that owner's total because a new transaction changes it.

Caffeine is local to one JVM. It is fast and simple. With three app replicas, each has different entries. Redis is a networked shared cache, so replicas see common entries. Redis adds network latency, serialization, availability, and operational concerns.

The base profile expires Caffeine entries after five minutes; `application-redis.yml` sets the same `time-to-live` for Redis, which otherwise keeps entries forever. Eviction runs when `create` returns, which is not guaranteed to be after the database commit, so a concurrent `totals` call could briefly re-cache an old value; the TTL bounds how long that can last.

Caching does not fix a bad query. Measure first, choose a safe key, define eviction, choose TTL, and decide how stale data may be.

## Assigned IDs and `save()`

Entities here create their UUID in the constructor. Spring Data decides "new or existing" by `id == null`, so without help it would treat every one as existing and call `merge`, which runs a `SELECT` before each `INSERT`. The entities implement `Persistable` with a transient `newEntity` flag that is cleared after persist or load, so `save` calls `persist` directly.

## Sorting and paging

`GET /api/transactions` accepts `sort` only on `occurredOn`, `createdAt`, `amount`, `currency` and `description`; anything else is a `400`. The service always appends `id` as a final tiebreak and defaults to newest first, because unsorted or tied pages can repeat or skip rows in PostgreSQL.

## Ownership and multi-tenancy

This project implements per-user ownership. Every row carries a local user UUID from JWT `sub`. A school portal may instead have a tenant ID plus user membership and roles. Then every query must include tenant scope, and the selected tenant must come from verified membership rather than a freely trusted header.

## Exercises

1. Enable SQL logging locally and count statements for list and detail endpoints.
2. Remove `JOIN FETCH`, access the category, and observe the query difference.
3. Add a description filter to the Specification.
4. Add a migration with a composite index and inspect `EXPLAIN ANALYZE`.
5. Run two requests for totals and observe the cache; create a transaction and verify eviction.
