-- =============================================================================
-- TUTORIAL: Flyway Database Migrations
-- =============================================================================
-- Flyway manages schema changes as versioned SQL scripts.
-- Each file runs EXACTLY ONCE, in version order (V1, V2, V3...).
-- On startup Flyway checks the "flyway_schema_history" table — if this
-- migration has already run, it is skipped. If not, it runs and is recorded.
--
-- FILE NAMING: V{version}__{description}.sql  (double underscore is required)
--
-- GOLDEN RULE: NEVER edit a migration that has already been applied.
-- If you need to change the schema, create a NEW migration (V5__, V6__...).
-- Editing an applied migration causes a checksum mismatch error on startup.
--
-- WHY FLYWAY INSTEAD OF ddl-auto: create-drop?
--   ddl-auto: create-drop recreates tables on every restart → wipes your data.
--   Flyway is additive: only new migrations run, existing data is preserved.
--   In production: always use ddl-auto: validate (checks schema, changes nothing).
-- =============================================================================

CREATE TABLE users (
    -- BIGSERIAL: auto-incrementing 64-bit integer (PostgreSQL).
    -- Equivalent to: id BIGINT DEFAULT nextval('users_id_seq') PRIMARY KEY.
    -- PRIMARY KEY implies: NOT NULL + UNIQUE + clustered index.
    id         BIGSERIAL    PRIMARY KEY,

    -- UNIQUE: enforced at DB level even if application code has a bug.
    -- VARCHAR(255): variable-length string, max 255 chars.
    -- NOT NULL: DB-level guard — the application also validates this.
    email      VARCHAR(255) NOT NULL UNIQUE,

    -- BCrypt hashes are always 60 chars but 255 gives headroom for algorithm changes.
    password   VARCHAR(255) NOT NULL,

    name       VARCHAR(255) NOT NULL,

    -- DEFAULT NOW(): DB sets this on INSERT.
    -- @CreationTimestamp in Java also sets it, but DB default is the safety net.
    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);
