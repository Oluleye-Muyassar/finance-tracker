# Read me first (plain-English guide)

The other chapters in `docs/` are complete, but they are dense. This page is the "friendly version" to read **before** them. It tells you what matters, what you can ignore for now, what order to learn things in, and how to know you actually understood each part.

---

## 1. What this project does (in 4 sentences)

People register and log in. Each person creates their own categories (Food, Transport…) and records their own transactions (money spent). The API only ever shows a person **their own** data. Behind the scenes it also sends a message to RabbitMQ every time a transaction is created.

---

## 2. A picture to hold in your head: the restaurant

| Restaurant | This project | What it does |
|---|---|---|
| Security guard at the door | Spring Security (`SecurityConfig`) | Checks your ticket (the JWT) before letting you in |
| Waiter | Controller (`TransactionController`) | Takes your order, hands it to the kitchen, brings back the answer. No decisions. |
| Kitchen / head chef | Service (`TransactionService`) | Applies the rules: "is this category really yours?", "save it", "record the event" |
| Storeroom clerk | Repository (`TransactionRepository`) | The only one who talks to the storeroom |
| Storeroom | PostgreSQL | Where everything is kept permanently |
| The printed bill you receive | Response record (`TransactionResponse`) | A clean copy of the data. You never receive the raw storeroom shelf (the entity). |

If you remember one rule: **Controller → Service → Repository → Database**. A request goes down that line, and the answer comes back up it.

---

## 3. What to learn first, and what to skip for now

The project teaches many things at once. That is exactly why it feels heavy. Split it into two groups.

**Core (learn these first, they are the spine of any backend job):**

- `auth/` and `security/`: register, login, JWT, refresh token
- `transaction/` and `category/`: controller → service → repository
- `db/migration/`: the tables
- `application.yml`: the settings

**Extras (come back to these later, the app works without understanding them):**

| Extra | Where | One-line meaning |
|---|---|---|
| Rate limiting | `ops/TransactionWriteRateLimitFilter` | Max 30 transaction creations per minute per IP |
| Metrics (AOP) | `ops/ServiceMetricsAspect` | Stopwatch around every service method |
| Messaging + outbox | `messaging/` | "Tell other systems a transaction was created" safely |
| Redis | `application-redis.yml` | Cache shared between servers (default cache is just in memory) |
| Docker/CI | `Dockerfile`, `.github/` | Packaging and automatic testing |

Every extra file now starts with a comment that says **EXTRA** so you know you may skip it on a first read.

---

## 4. Follow one request all the way through

Let's say Alice sends `POST /api/transactions` to record "Lunch, 125 NGN".

1. **`TransactionWriteRateLimitFilter`** (extra): "has this IP made more than 30 of these this minute?" If yes, the answer is `429` and nothing else runs.
2. **`SecurityConfig`**: reads the `Authorization: Bearer ...` header, checks the JWT signature, issuer and expiry, and checks the role is `USER`. Bad token → `401`.
3. **`TransactionController.create`**: Spring turns the JSON into a `CreateTransactionRequest` and runs the validation rules (`@NotNull`, `@DecimalMin`...). Bad input → `400`. The controller then reads **who Alice is from the token** (`authentication.getName()`), never from the JSON.
4. **`TransactionService.create`**: the real work. It builds the `Transaction`, checks that the category (if given) belongs to Alice, saves the transaction, and writes an outbox row.
5. **`TransactionRepository.save`**: Hibernate turns this into an `INSERT`.
6. **PostgreSQL commits** the transaction row and the outbox row together, or neither.
7. **Controller replies** `201 Created` with a `TransactionResponse`.
8. **Later (every ~5 seconds)**: `OutboxRelay` finds the unsent outbox row, publishes it to RabbitMQ, and `TransactionCreatedConsumer` writes an audit row.

Why is the owner taken from the token and not from the JSON? Because if the JSON could say `"ownerId": "bob"`, Alice could write into Bob's account. This is the single most important security idea in the project.

---

## 5. Words you will keep meeting

- **Entity**: a Java class that is one row of a table (`Transaction`, `Category`, `AppUser`).
- **DTO / record**: a small class that only carries data in or out of the API (`CreateTransactionRequest`, `TransactionResponse`).
- **Bean**: an object Spring creates and manages for you.
- **Dependency injection**: you list what a class needs in its constructor, and Spring hands those objects in. You almost never write `new` for services.
- **Migration**: a numbered SQL file (`V1__...sql`) that builds the database step by step. You never edit an old one.
- **JWT**: a signed text the server gives you after login. It says who you are. Anyone can read it, but nobody can change it without the server noticing.
- **Access token vs refresh token**: access token = short-lived (15 min) pass you show on every request. Refresh token = long-lived (30 days) voucher you swap for a new pass, and each voucher works only once.
- **Hash**: scrambling that cannot be reversed. Passwords are hashed with BCrypt, refresh tokens with SHA-256.
- **Authentication vs authorization**: "who are you?" vs "what are you allowed to do?"
- **Transaction (database)**: a group of database writes that succeed together or fail together. Not to be confused with the *finance* `Transaction` in this project, which is a money record. Same word, two meanings.
- **Lazy loading / N+1**: loading related rows only when touched can silently cause one extra query per row. `JOIN FETCH` is the fix used in `findDetail`.
- **Idempotent**: doing it twice has the same effect as doing it once (the consumer ignores duplicate messages).

---

## 6. A study plan with checkpoints

Do these in order. Each stage ends with questions. If you can answer them out loud without looking, move on.

### Stage 1: Run it and poke it (about 1 hour)

1. `docker compose up -d`. For this stage you mainly need PostgreSQL. If your machine is short on memory you can start only it with `docker compose up -d postgres`. I have not tested the app without RabbitMQ running, so expect some connection warnings in the logs in that case.
2. Start the app with the `local` profile (in IntelliJ: Run configuration → *Active profiles* = `local`).
3. Open `requests.http` in IntelliJ and run the requests from top to bottom with the green arrows.

Checkpoint: What status code did register return? What did you get back? What happens if you run "create transaction" without the Authorization header?

### Stage 2: Authentication (2 to 3 hours)

Read in this order: `AuthController` → `AppUser` → `DatabaseUserDetailsService` → `AuthService` → `RefreshToken` → `SecurityConfig`. Use `docs/01-security.md` beside it.

Try this: a JWT is readable. Paste your access token in place of `PASTE_TOKEN` and run:

```bash
python3 -c "import sys,base64,json; p=sys.argv[1].split('.')[1]; print(json.dumps(json.loads(base64.urlsafe_b64decode(p+'='*(-len(p)%4))),indent=2))" PASTE_TOKEN
```

You will see `sub`, `role`, `exp`. That is why you never put secrets inside a JWT.

Checkpoint:
- Why is the password never stored? What is stored instead?
- Why do we have two tokens instead of one?
- What happens if you use the same refresh token twice? (Try it.)
- Where in the code does `role: USER` become `ROLE_USER`?

### Stage 3: One feature end to end (2 to 3 hours)

Read `TransactionController` → `TransactionService.create` → `Transaction` → `TransactionRepository` → `V1` and `V3` migrations.

Try this: put a breakpoint (IntelliJ debugger) on the first line of `TransactionController.create`, `TransactionService.create`, and `Category` lookup, then send "create transaction" and step through with F8.

Checkpoint:
- Where does the owner ID come from?
- Why does `findByIdAndOwnerId` exist, when `findById` already exists?
- What is the difference between `CreateTransactionRequest`, `Transaction`, and `TransactionResponse`?
- Register a second user and request the first user's transaction id. What status do you get, and why that one and not 403?

### Stage 4: Look inside the database (1 hour)

```bash
docker compose exec postgres psql -U finance -d finance_tracker
```

Then try `\dt`, `select id, username, role from app_users;`, `select * from transactions;`, `select id, published_at, attempts from outbox_events;`, `select * from flyway_schema_history;`.

Checkpoint: Can you find the password hash? Is the raw password anywhere? What do `published_at` being null versus filled mean?

### Stage 5: Queries and caching (2 hours)

Read `TransactionService.search`, `TransactionRepository`, and `docs/02-data.md`.

Checkpoint: Which query is built dynamically, and why? Why is `totals` done with SQL `SUM` instead of a Java loop? What does `@Cacheable` skip when there is a cache hit, and what clears it?

### Stage 6: The extras (whenever you are ready)

Order: `docs/03-operations.md` → `docs/04-rabbitmq.md` → `docs/05-testing-docker-ci.md`.

Checkpoint for the outbox: Why not just call RabbitMQ directly inside `create`? (Hint: what if RabbitMQ is down but the database write succeeded?)

---

## 7. Small experiments that teach a lot

Each one changes one value and shows you the effect.

1. **Make the token die fast.** In `AuthService`, change `ACCESS_LIFETIME` to `Duration.ofMinutes(1)`. Log in, wait a minute, call a protected endpoint (401), then use the refresh token.
2. **Trigger the rate limiter.** In `TransactionWriteRateLimitFilter`, change `Bandwidth.simple(30, ...)` to `3`. Send 4 creates quickly and watch the 4th return 429.
3. **Break validation.** Send `"amount": 0` or `"currency": "ngn"` and read the `400` body. Then look at `ApiErrorHandler` and think about what a friendlier error would include.
4. **Cross the wall.** Create a transaction as Alice, then request it as Bob.
5. **Watch the outbox.** Create a transaction, immediately run `select published_at from outbox_events;`, wait ~5 seconds, run it again (RabbitMQ must be running for it to fill in).

---

## 8. Common problems and what they mean

| What you see | Usually means |
|---|---|
| `Could not resolve placeholder 'DB_URL'` or `'JWT_SECRET'` | You started without the `local` profile. Set `SPRING_PROFILES_ACTIVE=local`. |
| `Connection refused` on port `55432` | PostgreSQL is not running. `docker compose up -d`. |
| `JWT secret must contain at least 32 UTF-8 bytes` | Your secret is too short for HS256. |
| Flyway "checksum mismatch" or "validate failed" | A migration file changed after it was applied. For this disposable data: `docker compose down -v` then `up -d`. |
| `401` | No token, bad token, or expired token (or wrong username/password at login). |
| `403` | Token is valid but the role is not allowed. |
| `404` on something that exists | It exists, but it belongs to someone else. This is on purpose. |
| `409` | Duplicate username or duplicate category name. |
| `429` | Rate limiter. Wait a minute. |
| Integration tests seem to "do nothing" | They are skipped when Docker is not running. |
| Swagger page not found | It is only enabled in the `local` profile. |

---

## 9. When you want to go deeper

`docs/06-source-code-walkthrough.md` lists the job of every file in two lines each. Use it as a map when you get lost.
