-- =============================================================================
-- TUTORIAL: Why Refresh Tokens Need a Database Table
-- =============================================================================
-- Access tokens (JWTs) are STATELESS — the server doesn't store them.
-- This is efficient but means you can't revoke a JWT before it expires.
-- If a token is stolen, you're stuck waiting for it to expire (15 min).
--
-- Refresh tokens solve this by being STATEFUL — stored here so they can
-- be explicitly revoked (marked revoked=true) at any time:
--   - On logout     → revokeAllByUserId()
--   - On rotation   → revokeAllByUserId() before issuing new token
--   - On breach     → revokeAllByUserId() for the compromised user
--
-- TOKEN ROTATION:
--   Every /auth/refresh call revokes the old token and issues a new one.
--   A refresh token is single-use — if reused (stolen token), it's already revoked.
--   This is called "refresh token rotation" — an industry best practice.
-- =============================================================================

CREATE TABLE refresh_tokens (
    id         BIGSERIAL    PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    -- UUID string like "550e8400-e29b-41d4-a716-446655440000".
    -- 512 chars gives headroom if the format changes.
    -- UNIQUE: each token value must be globally unique.
    token      VARCHAR(512) NOT NULL UNIQUE,

    expires_at TIMESTAMP    NOT NULL,

    -- revoked=true means logout or token rotation happened.
    -- We don't delete immediately — the nightly cleanup job removes old rows.
    revoked    BOOLEAN      NOT NULL DEFAULT FALSE,

    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Used by RefreshTokenRepository.findByToken() on every /auth/refresh call
CREATE INDEX idx_refresh_tokens_token   ON refresh_tokens(token);

-- Used by RefreshTokenRepository.revokeAllByUserId() on logout/rotation
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
