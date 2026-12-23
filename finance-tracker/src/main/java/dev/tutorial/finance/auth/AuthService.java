package dev.tutorial.finance.auth;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private static final Duration ACCESS_LIFETIME = Duration.ofMinutes(15);
    private static final Duration REFRESH_LIFETIME = Duration.ofDays(30);

    private static final int MAX_PASSWORD_BYTES = 72;

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final SecureRandom random = new SecureRandom();

    AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens,
                PasswordEncoder passwords, AuthenticationManager authenticationManager,
                JwtEncoder jwtEncoder, @Value("${app.jwt.issuer}") String issuer) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwords = passwords;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
    }

    @Transactional
    public TokenPair register(String submittedUsername, String rawPassword) {
        if (exceedsBcryptLimit(rawPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 bytes in UTF-8");
        }
        var username = normalize(submittedUsername);
        try {

            var account = users.saveAndFlush(new AppUser(username, passwords.encode(rawPassword)));
            return issuePair(account);
        } catch (DataIntegrityViolationException duplicateUsername) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already registered");
        }
    }

    @Transactional
    public TokenPair login(String submittedUsername, String rawPassword) {
        if (exceedsBcryptLimit(rawPassword)) {

            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        var username = normalize(submittedUsername);

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, rawPassword));
        } catch (org.springframework.security.core.AuthenticationException invalidCredentials) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        var account = users.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Invalid username or password"));
        return issuePair(account);
    }

    @Transactional
    public TokenPair refresh(String rawRefreshToken) {
        var now = Instant.now();

        var stored = refreshTokens.findByTokenHash(hash(rawRefreshToken))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Invalid refresh token"));

        if (stored.isRevoked() || stored.isExpired(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Refresh token is expired or already used");
        }

        stored.revoke(now);
        return issuePair(stored.getUser());
    }

    private TokenPair issuePair(AppUser user) {
        var now = Instant.now();
        var accessExpiresAt = now.plus(ACCESS_LIFETIME);

        var claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .subject(user.getId().toString())
            .issuedAt(now)
            .expiresAt(accessExpiresAt)
            .claim("username", user.getUsername())
            .claim("role", user.getRole())
            .build();

        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var accessToken = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        var tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        var rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        refreshTokens.save(new RefreshToken(
            user, hash(rawRefreshToken), now.plus(REFRESH_LIFETIME)));

        return new TokenPair(accessToken, rawRefreshToken,
            ACCESS_LIFETIME.toSeconds(), "Bearer");
    }

    private String hash(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("JVM does not provide SHA-256", impossible);
        }
    }

    private String normalize(String username) {
        return normalizeUsername(username);
    }

    static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean exceedsBcryptLimit(String rawPassword) {
        return rawPassword != null
            && rawPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    public record TokenPair(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        String tokenType
    ) { }
}
