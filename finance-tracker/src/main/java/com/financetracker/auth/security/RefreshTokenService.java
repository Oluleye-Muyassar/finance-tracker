package com.financetracker.auth.security;

import com.financetracker.exception.InvalidTokenException;
import com.financetracker.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * TUTORIAL: Refresh Token Lifecycle Management
 * ---------------------------------------------
 * This service owns the complete lifecycle of refresh tokens:
 *   create()   — generates a new UUID token and persists it
 *   validate() — checks the token exists, isn't revoked, and hasn't expired
 *   revokeAll()— marks all tokens for a user revoked (called on logout / rotation)
 *   cleanup()  — scheduled nightly job to purge stale tokens from the DB
 *
 * WHY UUID FOR THE TOKEN VALUE?
 *   UUID.randomUUID() generates a cryptographically random 128-bit value.
 *   The probability of two UUIDs colliding is astronomically small (~1 in 2^122).
 *   It's opaque (contains no decodable information), unpredictable, and unique.
 *   The DB has a UNIQUE constraint on the token column as a final safety net.
 *
 * validate() ERROR MESSAGES:
 *   We give specific messages for "revoked" vs "expired" to help clients
 *   understand what happened. Both map to 401 Unauthorized via GlobalExceptionHandler.
 *   "Revoked" = user logged out or another device refreshed first.
 *   "Expired" = 30 days passed without use → user must log in again.
 *
 * @Scheduled(cron = "0 0 2 * * *"):
 *   Cron expression breakdown:
 *     0     → second 0
 *     0     → minute 0
 *     2     → hour 2 (2:00 AM)
 *     *     → any day of month
 *     *     → any month
 *     *     → any day of week
 *   So: runs every night at 2:00 AM.
 *   Low-traffic time → minimal performance impact.
 *   Requires @EnableScheduling on FinanceTrackerApplication.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-token-expiration-ms}")
    private long refreshTokenExpirationMs;

    /**
     * Creates and persists a new refresh token for the given user.
     * Called by AuthService.buildAuthResponse() after every successful login/register.
     * The token value is a random UUID — unpredictable and unique.
     */
    @Transactional
    public RefreshToken create(User user) {
        RefreshToken token = RefreshToken.builder()
            .user(user)
            .token(UUID.randomUUID().toString())
            // Convert ms to nanoseconds for LocalDateTime arithmetic
            .expiresAt(LocalDateTime.now().plusNanos(refreshTokenExpirationMs * 1_000_000))
            .revoked(false)
            .build();
        return refreshTokenRepository.save(token);
    }

    /**
     * Validates the given token string.
     * Throws InvalidTokenException (→ 401) if:
     *   - Token doesn't exist in the DB (never issued or already deleted)
     *   - Token has been revoked (logout or prior rotation)
     *   - Token has expired (30 days old)
     * Returns the full RefreshToken entity so the caller can access the User.
     */
    @Transactional(readOnly = true)
    public RefreshToken validate(String tokenString) {
        RefreshToken token = refreshTokenRepository.findByToken(tokenString)
            .orElseThrow(() -> new InvalidTokenException("Refresh token not found"));

        if (!token.isValid()) {
            throw new InvalidTokenException(token.isRevoked()
                ? "Refresh token has been revoked — please log in again"
                : "Refresh token has expired — please log in again");
        }
        return token;
    }

    /**
     * Revokes ALL refresh tokens for the given user.
     * Called on logout and on every token rotation.
     * @Transactional is required because RefreshTokenRepository.revokeAllByUserId
     * is a @Modifying query that issues an UPDATE statement.
     */
    @Transactional
    public void revokeAll(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    /**
     * Nightly cleanup — deletes expired and revoked tokens from the DB.
     * Without this, the refresh_tokens table grows forever.
     * @Scheduled requires @EnableScheduling on the main application class.
     * @Transactional required because deleteExpiredAndRevoked is @Modifying.
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void cleanupExpiredTokens() {
        refreshTokenRepository.deleteExpiredAndRevoked(LocalDateTime.now());
    }
}
