package com.financetracker.auth.security;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * TUTORIAL: Repository with @Modifying Queries
 * ----------------------------------------------
 * Standard Spring Data derived queries (findBy...) generate SELECT statements.
 * For UPDATE and DELETE we need @Query + @Modifying.
 *
 * @Modifying tells Spring Data that this query changes data (not just reads it).
 * Without @Modifying, Spring Data would throw an exception on UPDATE/DELETE queries.
 * @Modifying must always be paired with @Transactional (either on the method
 * or on the calling service method).
 *
 * JPQL vs SQL:
 *   We write JPQL (Java Persistence Query Language) — it uses entity class names
 *   and field names, not table/column names.
 *   JPQL: UPDATE RefreshToken r SET r.revoked = true WHERE r.user.id = :userId
 *   SQL:  UPDATE refresh_tokens SET revoked = true WHERE user_id = ?
 *   Hibernate translates JPQL to the appropriate SQL for our database.
 *
 * revokeAllByUserId — used on logout and token rotation.
 *   Bulk UPDATE: more efficient than loading all tokens and saving each one.
 *   One SQL statement, one round-trip, regardless of how many tokens the user has.
 *
 * deleteExpiredAndRevoked — called by the nightly scheduled cleanup job.
 *   Removes tokens that are no longer useful to keep in the DB.
 *   Without this, the table would grow forever.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** Look up a token by its string value — used during /auth/refresh validation. */
    Optional<RefreshToken> findByToken(String token);

    /**
     * Marks ALL refresh tokens for a given user as revoked.
     * Called on logout and on every token rotation (refresh).
     * @Modifying + @Transactional (on the calling service method) required.
     */
    @Modifying
    @Query("UPDATE RefreshToken r SET r.revoked = true WHERE r.user.id = :userId")
    void revokeAllByUserId(@Param("userId") Long userId);

    /**
     * Deletes expired or revoked tokens — called nightly by RefreshTokenService.
     * :cutoff = LocalDateTime.now() at call time.
     * Tokens expiring before cutoff AND already-revoked tokens are both removed.
     */
    @Modifying
    @Query("DELETE FROM RefreshToken r WHERE r.expiresAt < :cutoff OR r.revoked = true")
    void deleteExpiredAndRevoked(@Param("cutoff") LocalDateTime cutoff);
}
