package com.financetracker.auth.service;

import com.financetracker.auth.dto.*;
import com.financetracker.auth.security.*;
import com.financetracker.exception.EmailAlreadyExistsException;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * TUTORIAL: Authentication Service
 * ----------------------------------
 * Contains business logic for the four auth operations:
 *   register() — create account, issue token pair
 *   login()    — verify credentials, issue token pair
 *   refresh()  — rotate refresh token, issue new token pair
 *   logout()   — revoke all refresh tokens for the user
 *
 * @Service — marks this as a Spring-managed service bean.
 *   Spring detects it via component scan and makes it injectable everywhere.
 *
 * @RequiredArgsConstructor (Lombok) — generates a constructor with all final fields.
 *   Spring uses CONSTRUCTOR injection (not @Autowired field injection) because:
 *   - Makes dependencies explicit and visible
 *   - The class is immutable after construction
 *   - Easier to test (you can pass mocks directly to the constructor)
 *
 * WHY WE USE AuthenticationManager INSTEAD OF CHECKING PASSWORDS MANUALLY:
 *   We could do: passwordEncoder.matches(request.password(), user.getPassword())
 *   But going through AuthenticationManager means Spring Security also runs:
 *   - isAccountNonLocked() check
 *   - isAccountNonExpired() check
 *   - isCredentialsNonExpired() check
 *   - isEnabled() check
 *   All defined in UserPrincipal. Always use the manager.
 *
 * TOKEN ROTATION IN refresh():
 *   We revoke ALL existing refresh tokens before issuing new ones.
 *   This means a refresh token is single-use — once exchanged, it's gone.
 *   If an attacker steals and uses a refresh token, the legitimate user's
 *   next refresh fails → they notice something is wrong → they log in again.
 *
 * buildAuthResponse() private method:
 *   Extracts the repeated "generate both tokens and build response" logic
 *   into one place. Called by register(), login(), and refresh().
 *   DRY principle: Don't Repeat Yourself.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository        userRepository;
    private final PasswordEncoder       passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil               jwtUtil;
    private final RefreshTokenService   refreshTokenService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Check for duplicate email BEFORE trying to save
        // More informative than catching a DataIntegrityViolationException from the DB
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException("Email already registered: " + request.email());
        }

        User user = User.builder()
            .name(request.name())
            .email(request.email())
            .password(passwordEncoder.encode(request.password()))  // BCrypt hash, never plain text
            .build();

        userRepository.save(user);
        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        // Throws BadCredentialsException on wrong password → GlobalExceptionHandler → 401
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        // At this point credentials are verified — safe to load the user
        User user = userRepository.findByEmail(request.email()).orElseThrow();
        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        // Validates existence, not-revoked, not-expired — throws 401 if any check fails
        RefreshToken existing = refreshTokenService.validate(request.refreshToken());
        User user = existing.getUser();

        // TOKEN ROTATION: revoke old token first, then issue a new pair
        refreshTokenService.revokeAll(user.getId());
        return buildAuthResponse(user);
    }

    @Transactional
    public MessageResponse logout(Long userId) {
        // Revoke all refresh tokens for this user — access tokens expire naturally (15 min)
        refreshTokenService.revokeAll(userId);
        return new MessageResponse("Logged out successfully");
    }

    /**
     * Builds the AuthResponse by generating both tokens.
     * Encapsulates the repeated pattern: wrap user → generate access token → create refresh token.
     */
    private AuthResponse buildAuthResponse(User user) {
        UserPrincipal principal    = new UserPrincipal(user);
        String        accessToken  = jwtUtil.generateAccessToken(principal);
        RefreshToken  refreshToken = refreshTokenService.create(user);
        return new AuthResponse(
            accessToken,
            refreshToken.getToken(),
            user.getEmail(),
            user.getName(),
            jwtUtil.getAccessTokenExpirationMs()
        );
    }
}
