package com.financetracker.auth.security;

import com.financetracker.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

/**
 * TUTORIAL: Refresh Token Entity — Why Tokens Need a Database
 * ------------------------------------------------------------
 * Access tokens (JWTs) are STATELESS — the server doesn't store them.
 * This is efficient (no DB lookup per request) but has a drawback:
 * you cannot revoke a JWT before it expires. If a token is stolen,
 * you're stuck waiting for it to expire (up to 15 minutes).
 *
 * Refresh tokens solve the revocation problem by being STATEFUL —
 * stored in the database so they can be explicitly invalidated.
 *
 * TWO-TOKEN STRATEGY:
 *   Access token  → short-lived JWT (15 min). Stateless. Fast to validate.
 *                   Client sends this in: Authorization: Bearer <token>
 *
 *   Refresh token → long-lived opaque UUID (30 days). Stored in DB.
 *                   Client sends this to /auth/refresh to get a new access token.
 *                   Can be revoked at any time (logout, password change, security breach).
 *
 * TOKEN ROTATION:
 *   Every time /auth/refresh is called, we:
 *   1. Validate the submitted refresh token
 *   2. Revoke ALL existing refresh tokens for that user
 *   3. Issue a brand new refresh token + access token pair
 *   This means a refresh token can only be used ONCE. If an attacker
 *   steals a refresh token and uses it, the legitimate user's next refresh
 *   attempt will fail → detectable security event.
 *
 * isValid() business logic on the entity:
 *   Putting this logic directly on the entity is intentional.
 *   The entity knows its own state (revoked, expiresAt) — it's the right
 *   place for this check. Services call token.isValid() cleanly.
 */
@Entity
@Table(name = "refresh_tokens")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RefreshToken {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The user this token belongs to. Cascade delete handled by DB FK. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * The token value itself — a UUID string like "550e8400-e29b-41d4-a716-446655440000".
     * Opaque: contains no decodable information (unlike JWT).
     * 512 chars for headroom if we ever switch to a longer format.
     */
    @Column(nullable = false, unique = true, length = 512)
    private String token;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    /** Set to true on logout or token rotation. Checked in isValid(). */
    @Column(nullable = false)
    private boolean revoked = false;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    /** True if the current time has passed the expiry timestamp. */
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    /** Token is valid only if it hasn't been revoked AND hasn't expired. */
    public boolean isValid() {
        return !revoked && !isExpired();
    }
}
