-- =============================================================================
-- TUTORIAL: Foreign Keys, Constraints, and Indexes
-- =============================================================================

CREATE TABLE transactions (
    id          BIGSERIAL      PRIMARY KEY,

    -- FOREIGN KEY: user_id must exist in the users table.
    -- ON DELETE CASCADE: deleting a user automatically deletes all their transactions.
    -- Without CASCADE, deleting a user with transactions would violate the FK constraint.
    user_id     BIGINT         NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    -- DECIMAL(12, 2): exact decimal type — NEVER use FLOAT or DOUBLE for money.
    --   12 = total significant digits, 2 = digits after decimal point.
    --   Supports values up to 9,999,999,999.99.
    -- CHECK(amount > 0): DB-level guard against zero or negative amounts.
    --   Service layer also validates with @Positive — defence in depth.
    amount      DECIMAL(12, 2) NOT NULL CHECK (amount > 0),

    -- VARCHAR + CHECK acts like an enum but is easier to ALTER later.
    -- EnumType.STRING in JPA ensures "INCOME"/"EXPENSE" strings are stored.
    type        VARCHAR(10)    NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),

    -- Stored lowercase — normalised by TransactionService before saving.
    -- Lowercase normalisation ensures "Food" and "food" are the same category.
    category    VARCHAR(100)   NOT NULL,

    -- TEXT (no length limit): optional free-text note.
    -- No NOT NULL — NULL is explicitly allowed.
    description TEXT,

    -- DATE (not TIMESTAMP): stores YYYY-MM-DD only. No time, no timezone confusion.
    date        DATE           NOT NULL,

    created_at  TIMESTAMP      NOT NULL DEFAULT NOW()
);

-- =============================================================================
-- INDEXES — Why They Matter
-- =============================================================================
-- Without indexes: every query scans the FULL table (O(n) — slow at scale).
-- With indexes: the DB jumps directly to matching rows  (O(log n) — fast).
-- Cost: slightly slower INSERT/UPDATE; extra storage. Worth it for read-heavy APIs.
--
-- We add indexes on columns used in WHERE clauses in TransactionRepository.
-- Each query filters by user_id first, so a composite index (user_id, X)
-- is more efficient than two separate single-column indexes.
-- =============================================================================

-- Covers: WHERE user_id = ?  (every single query)
CREATE INDEX idx_transactions_user_id  ON transactions(user_id);

-- Covers: WHERE user_id = ? AND date BETWEEN ? AND ?
CREATE INDEX idx_transactions_date     ON transactions(user_id, date);

-- Covers: WHERE user_id = ? AND LOWER(category) = ?
CREATE INDEX idx_transactions_category ON transactions(user_id, category);

-- Covers: WHERE user_id = ? AND type = ?
CREATE INDEX idx_transactions_type     ON transactions(user_id, type);
