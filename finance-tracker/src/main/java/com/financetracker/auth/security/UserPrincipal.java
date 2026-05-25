package com.financetracker.auth.security;

import com.financetracker.user.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;

/**
 * TUTORIAL: The Adapter Pattern — bridging JPA and Spring Security
 * ----------------------------------------------------------------
 * Spring Security requires every authenticated user to be represented by
 * an object that implements UserDetails. Rather than forcing our User JPA
 * entity to implement that interface (which mixes concerns), we use the
 * Adapter Pattern: this class WRAPS the User entity and implements UserDetails
 * on its behalf.
 *
 * FLOW — how UserPrincipal fits into a request:
 *   1. Client sends: Authorization: Bearer <jwt-token>
 *   2. JwtAuthFilter extracts the email from the token
 *   3. SecurityConfig.userDetailsService() loads the User from the DB by email
 *   4. Wraps it in a new UserPrincipal(user)
 *   5. Stores the UserPrincipal in the SecurityContext for this request
 *   6. Controller receives it via @AuthenticationPrincipal UserPrincipal principal
 *   7. Controller calls principal.getId() to know which user made the request
 *
 * WHAT IS THE SecurityContext?
 *   A thread-local holder that stores the currently authenticated principal
 *   for the duration of a single request. It is cleared automatically when
 *   the request finishes. Because it's thread-local, concurrent requests
 *   each have their own SecurityContext — no interference.
 *
 * WHY @Getter ON THE CLASS?
 *   Lombok generates getters for all fields AND methods like getId() and getName()
 *   which delegate to the wrapped user. Controllers use principal.getId() instead
 *   of principal.getUser().getId() — cleaner and decoupled from the inner structure.
 */
@Getter
public class UserPrincipal implements UserDetails {

    /**
     * The full User entity. Stored so we can access id, name, email, etc.
     * without additional database queries.
     */
    private final User user;

    public UserPrincipal(User user) {
        this.user = user;
    }

    /** Used in controllers: principal.getId() instead of principal.getUser().getId() */
    public Long getId()     { return user.getId(); }

    /** Used in AuthService when building the AuthResponse. */
    public String getName() { return user.getName(); }

    // ── UserDetails interface ────────────────────────────────────────────────

    /**
     * Returns the roles/permissions for this user.
     * We have no role system (every user has equal access to their own data),
     * so we return an empty list.
     * To add roles later: return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(); }

    /**
     * Spring Security uses this to verify the submitted password during login.
     * DaoAuthenticationProvider calls passwordEncoder.matches(rawPassword, getPassword()).
     */
    @Override
    public String getPassword() { return user.getPassword(); }

    /**
     * Spring Security's "username" concept = whatever unique identifier is used for login.
     * We use email. This value is also stored as the JWT "sub" (subject) claim.
     */
    @Override
    public String getUsername() { return user.getEmail(); }

    /**
     * The four boolean methods are account-status checks Spring Security calls
     * after loading UserDetails. All return true because we have no account-locking,
     * expiry, or credential-rotation policy. Add real logic here when needed.
     */
    @Override public boolean isAccountNonExpired()     { return true; }
    @Override public boolean isAccountNonLocked()      { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled()               { return true; }
}
