package com.financetracker.auth;

import com.financetracker.auth.dto.*;
import com.financetracker.auth.security.*;
import com.financetracker.auth.service.AuthService;
import com.financetracker.exception.EmailAlreadyExistsException;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * TUTORIAL: Unit Testing with Mockito
 * -------------------------------------
 * Unit tests verify ONE class in isolation. All its dependencies are replaced
 * with "mocks" — fake objects that return controlled, predictable responses.
 *
 * WHY UNIT TESTS?
 *   - Run in milliseconds (no DB, no server, no network)
 *   - Fail PRECISELY: if AuthServiceTest fails, the bug is in AuthService
 *   - Verify edge cases easily (just configure the mock to return the edge case)
 *   - Document expected behaviour: test names = specification
 *
 * @ExtendWith(MockitoExtension.class):
 *   Activates Mockito's JUnit 5 integration. Without this, @Mock and
 *   @InjectMocks annotations are not processed.
 *
 * @Mock:
 *   Creates a fake (mock) implementation of the type.
 *   By default: methods return null / 0 / empty. Void methods do nothing.
 *   You configure specific behaviour with: when(mock.method()).thenReturn(value)
 *
 * @InjectMocks:
 *   Creates a REAL instance of AuthService and injects all @Mock fields
 *   into it via constructor injection (because AuthService uses @RequiredArgsConstructor).
 *   This is the class under test — everything else is mocked.
 *
 * verify():
 *   Asserts a mock method was called with specific arguments.
 *   verify(userRepository).save(any(User.class)) — confirms save() was called once.
 *   verify(userRepository, never()).save(any())  — confirms save() was NOT called.
 *
 * TEST METHOD NAMING: methodName_scenario_expectedOutcome
 *   e.g. register_savesUser_andReturnsToken
 *   Makes test failure messages immediately descriptive without reading the body.
 *
 * PATTERN: Arrange → Act → Assert
 *   Arrange: set up mock behaviours and test input
 *   Act:     call the method under test
 *   Assert:  verify output and side effects
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository        userRepository;
    @Mock PasswordEncoder       passwordEncoder;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtUtil               jwtUtil;
    @Mock RefreshTokenService   refreshTokenService;

    /** The class under test — real instance with mocked dependencies injected. */
    @InjectMocks AuthService authService;

    @Test
    void register_savesUser_andReturnsBothTokens() {
        // ARRANGE
        when(userRepository.existsByEmail("jane@test.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);   // simulate DB assigning an ID
            return u;
        });
        when(jwtUtil.generateAccessToken(any())).thenReturn("access-token");
        when(jwtUtil.getAccessTokenExpirationMs()).thenReturn(900000L);
        RefreshToken rt = new RefreshToken();
        rt.setToken("refresh-token");
        when(refreshTokenService.create(any())).thenReturn(rt);

        // ACT
        AuthResponse response = authService.register(
            new RegisterRequest("Jane", "jane@test.com", "password123"));

        // ASSERT
        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.email()).isEqualTo("jane@test.com");
        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void register_throws_whenEmailAlreadyTaken() {
        when(userRepository.existsByEmail("taken@test.com")).thenReturn(true);

        assertThatThrownBy(() ->
            authService.register(new RegisterRequest("Jane", "taken@test.com", "password123"))
        )
            .isInstanceOf(EmailAlreadyExistsException.class)
            .hasMessageContaining("already registered");

        // Critical: confirm we never attempted to save a duplicate user
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_returnsTokenPair_onValidCredentials() {
        // authenticationManager.authenticate() not throwing = success
        User user = User.builder().id(1L).email("jane@test.com").name("Jane").build();
        when(userRepository.findByEmail("jane@test.com")).thenReturn(Optional.of(user));
        when(jwtUtil.generateAccessToken(any())).thenReturn("access-token");
        when(jwtUtil.getAccessTokenExpirationMs()).thenReturn(900000L);
        RefreshToken rt = new RefreshToken(); rt.setToken("refresh-token");
        when(refreshTokenService.create(any())).thenReturn(rt);

        AuthResponse response = authService.login(
            new LoginRequest("jane@test.com", "password123"));

        assertThat(response.accessToken()).isEqualTo("access-token");
        // verify AuthenticationManager was actually called (not bypassed)
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }

    @Test
    void login_throws_onBadCredentials() {
        // Configure mock to throw when authenticate() is called
        doThrow(new BadCredentialsException("Bad credentials"))
            .when(authenticationManager).authenticate(any());

        assertThatThrownBy(() ->
            authService.login(new LoginRequest("jane@test.com", "wrong"))
        ).isInstanceOf(BadCredentialsException.class);
    }
}
