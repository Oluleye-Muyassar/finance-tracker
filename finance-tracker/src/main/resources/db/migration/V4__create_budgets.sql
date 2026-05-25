-- =============================================================================
-- TUTORIAL: Unique Constraints for Business Rules
-- =============================================================================
-- A user should have at most ONE budget per category per month per year.
-- This is a BUSINESS RULE — enforced at the DB level for data integrity.
--
-- UNIQUE CONSTRAINT vs UNIQUE INDEX:
--   Both prevent duplicates. CONSTRAINT gives a named violation error
--   (easier to handle in application code). They are functionally identical.
--
-- The upsert logic in BudgetService relies on this constraint:
--   "If a row already exists for (user_id, category, month, year) → update it.
--    Otherwise → insert a new row."
--   The UNIQUE constraint guarantees this invariant at the DB level too.
-- =============================================================================

CREATE TABLE budgets (
    id           BIGSERIAL      PRIMARY KEY,
    user_id      BIGINT         NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    -- Stored lowercase — normalised by BudgetService.
    category     VARCHAR(100)   NOT NULL,

    -- The maximum the user wants to spend on this category this month.
    limit_amount DECIMAL(12, 2) NOT NULL CHECK (limit_amount > 0),

    -- CHECK constraints enforce the valid range at DB level.
    month        INT            NOT NULL CHECK (month BETWEEN 1 AND 12),
    year         INT            NOT NULL CHECK (year >= 2000),

    created_at   TIMESTAMP      NOT NULL DEFAULT NOW(),

    -- Named constraint: one budget per user per category per month per year.
    -- BudgetRepository.findByUserIdAndCategoryIgnoreCaseAndMonthAndYear uses this slot.
    CONSTRAINT uq_budget_slot UNIQUE (user_id, category, month, year)
);

CREATE INDEX idx_budgets_user_id ON budgets(user_id);
