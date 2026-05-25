package com.financetracker.auth.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * TUTORIAL: JSON Web Tokens (JWT)
 * --------------------------------
 * A JWT is a compact, URL-safe string with THREE parts separated by dots:
 *
 *   eyJhbGciOiJIUzI1NiJ9  .  eyJzdWIiOiJqYW5lQHRlc3QuY29tIn0  .  SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV
 *   ↑ Header (Base64)         ↑ Payload / Claims (Base64)           ↑ Signature (HMAC-SHA256)
 *
 * HEADER:  { "alg": "HS256", "typ": "JWT" }
 * PAYLOAD: { "sub": "jane@test.com", "iat": 1714300000, "exp": 1714300900 }
 * SIGNATURE: HMAC-SHA256(base64(header) + "." + base64(payload), secret)
 *
 * The SIGNATURE makes tokens tamper-proof. If anyone modifies the payload
 * (e.g. changes the email), the signature no longer matches and the server
 * rejects it. No database lookup is needed — the token is self-verifying.
 *
 * KEY CLAIMS:
 *   sub  → subject: who the token is about (we use email)
 *   iat  → issued-at: Unix timestamp when the token was created
 *   exp  → expiry: Unix timestamp after which the token is rejected
 *
 * ACCESS TOKEN LIFETIME: 15 minutes (configurable via env var).
 *   Short-lived on purpose — if a token is stolen, it becomes useless quickly.
 *   The client uses the refresh token to get a new access token silently.
 *
 * LIBRARY: jjwt (io.jsonwebtoken)
 *   Jwts.builder()...compact()       → creates a signed token string
 *   Jwts.parser()...parseSignedClaims() → verifies signature AND expiry, returns claims
 *
 * @Component — registers this as a Spring bean so it can be @Autowired
 *   wherever needed (AuthService, JwtAuthFilter).
 */
@Component
public class JwtUtil {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.access-token-expiration-ms}")
    private long accessTokenExpirationMs;

    /**
     * Builds a cryptographic key from the secret string.
     * Keys.hmacShaKeyFor() wraps raw bytes in a SecretKey for HMAC-SHA256.
     * Called as a method (not cached as a field) so it always reads the
     * current value of `secret` after Spring has injected it.
     */
    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Generates a signed JWT access token for the given user.
     *
     * Steps:
     *   1. subject(email)   → stores the email as the "sub" claim
     *   2. issuedAt(now)    → records when the token was created
     *   3. expiration(...)  → records when it expires (now + 15 min)
     *   4. signWith(key())  → signs with HMAC-SHA256 using our secret
     *   5. compact()        → serialises to the final "aaa.bbb.ccc" string
     */
    public String generateAccessToken(UserDetails user) {
        Date now = new Date();
        return Jwts.builder()
            .subject(user.getUsername())   // email
            .issuedAt(now)
            .expiration(new Date(now.getTime() + accessTokenExpirationMs))
            .signWith(key())
            .compact();
    }

    /**
     * Parses the token and returns the "sub" (email) claim.
     * verifyWith(key()) automatically checks:
     *   - Signature is valid (not tampered)
     *   - Token is not expired
     * Throws JwtException if either check fails.
     */
    public String extractEmail(String token) {
        return Jwts.parser()
            .verifyWith(key()).build()
            .parseSignedClaims(token)
            .getPayload().getSubject();
    }

    /**
     * Final sanity check after signature verification.
     * Confirms the email in the token matches the loaded UserDetails.
     * Guards against edge cases like a token for a deleted-then-recreated email.
     */
    public boolean isValid(String token, UserDetails user) {
        try {
            return extractEmail(token).equals(user.getUsername());
        } catch (JwtException | IllegalArgumentException e) {
            return false;  // malformed, expired, or bad signature
        }
    }

    public long getAccessTokenExpirationMs() { return accessTokenExpirationMs; }
}
