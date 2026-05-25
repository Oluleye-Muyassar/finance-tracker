package com.financetracker.config;

import com.financetracker.auth.security.*;
import com.financetracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * TUTORIAL: Spring Security Configuration
 * -----------------------------------------
 * The central class that wires all security components together.
 * Read this AFTER understanding UserPrincipal, JwtUtil, and JwtAuthFilter.
 *
 * @EnableWebSecurity — activates Spring Security's web support.
 *   Without this annotation, the security filter chain is not registered
 *   and no requests would be protected.
 *
 * STATELESS SESSIONS:
 *   SessionCreationPolicy.STATELESS tells Spring Security:
 *   - Never create an HTTP session
 *   - Never use an existing session for authentication
 *   Each request MUST carry its own JWT. This is essential for REST APIs:
 *   - No server-side session storage needed
 *   - Scales horizontally (any instance handles any request)
 *   - No sticky sessions required in load balancers
 *
 * CSRF DISABLED:
 *   CSRF (Cross-Site Request Forgery) protection is needed for COOKIE-based auth.
 *   An attacker can trick a browser into sending cookies, but not custom headers.
 *   Since we use JWTs in the Authorization header (not cookies), CSRF is irrelevant.
 *   Disabling it removes unnecessary complexity.
 *
 * ROUTE PERMISSIONS:
 *   .permitAll() → no token needed (public routes)
 *   .authenticated() → valid JWT required (everything else)
 *   Order matters: Spring checks rules top-to-bottom and uses the first match.
 *
 * DaoAuthenticationProvider:
 *   Handles username+password authentication during login.
 *   1. Calls userDetailsService.loadUserByUsername(email)
 *   2. Calls passwordEncoder.matches(rawPassword, hashedPassword)
 *   3. Checks UserPrincipal boolean flags (isEnabled, isAccountNonLocked, etc.)
 *   "Dao" = Data Access Object — retrieves credentials from the database.
 *
 * BCryptPasswordEncoder:
 *   BCrypt is a password-hashing function designed to be computationally slow.
 *   Slow = brute-force attacks take much longer.
 *   Default strength = 10 → ~100ms to hash/verify on modern hardware.
 *   Always hashes with a random salt — same password produces different hash each time.
 *   encoder.matches(raw, hash) extracts the salt from the hash and re-computes.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter  jwtAuthFilter;
    private final UserRepository userRepository;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public routes — no JWT needed
                .requestMatchers(
                    "/api/v1/auth/register",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
                    "/actuator/health", "/actuator/info"  // probes can be public
                ).permitAll()
                // All other routes require a valid JWT
                .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            // Run JwtAuthFilter BEFORE Spring's form-login filter
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    /**
     * Loads the User by email and wraps it in UserPrincipal.
     * Called by JwtAuthFilter on every authenticated request.
     * Also called by DaoAuthenticationProvider during login.
     *
     * Lambda: email → load User → wrap in UserPrincipal → return.
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return email -> {
            var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
            return new UserPrincipal(user);
        };
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        var provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService());
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /**
     * AuthenticationManager is the entry point for authentication attempts.
     * AuthService injects it to trigger programmatic authentication:
     *   authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, password))
     * Spring Boot auto-configures it to use our authenticationProvider bean.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
}
