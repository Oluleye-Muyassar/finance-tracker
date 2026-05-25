package com.financetracker.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/**
 * TUTORIAL: JWT Authentication Filter
 * -------------------------------------
 * This filter runs on EVERY HTTP request, before it reaches any controller.
 * Its job: if the request has a valid JWT access token, authenticate the user
 * for this request by populating the SecurityContext.
 *
 * EXTENDS OncePerRequestFilter:
 *   Spring guarantees doFilterInternal() runs exactly ONCE per request,
 *   even with async dispatch or error forwarding (which can trigger filters twice).
 *
 * WHERE IT SITS IN THE FILTER CHAIN:
 *   Request → CorrelationIdFilter → RateLimitFilter → JwtAuthFilter
 *           → [Spring Security filters] → DispatcherServlet → Controller
 *
 *   We register it BEFORE UsernamePasswordAuthenticationFilter (SecurityConfig).
 *   That filter handles form-login (which we don't use). Our filter runs first
 *   and sets authentication so Spring Security doesn't challenge the request.
 *
 * HAPPY PATH (valid token):
 *   1. Extract "Bearer <token>" from the Authorization header
 *   2. Parse the JWT → extract email from "sub" claim (JwtUtil validates signature + expiry)
 *   3. Load the UserPrincipal from the DB (confirms user still exists)
 *   4. Call isValid() → cross-checks email in token matches loaded user
 *   5. Build a UsernamePasswordAuthenticationToken → store in SecurityContext
 *   6. Add userId to MDC → appears in every log line for this request
 *   7. Continue the filter chain → controller receives authenticated request
 *
 * SAD PATH (no/invalid token):
 *   Skip steps 2-6. SecurityContext stays empty.
 *   Spring Security sees unauthenticated request → 401 for protected routes.
 *   Public routes (/auth/register, /auth/login) don't need authentication → pass through.
 *
 * MDC (Mapped Diagnostic Context):
 *   A thread-local map that Logback reads and includes in every log statement.
 *   By putting userId here, every log line in this request is automatically
 *   tagged with the user — zero effort in the service/repository code.
 *   MUST be removed in the finally block — threads are reused from a pool.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil            jwtUtil;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest  request,
                                    HttpServletResponse response,
                                    FilterChain         chain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        // No token → pass the request along unauthenticated
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        try {
            String token = header.substring(7);   // strip "Bearer " prefix
            String email = jwtUtil.extractEmail(token);   // also validates signature + expiry

            // Only authenticate if we have an email AND the request isn't already authenticated
            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {

                // Load the UserPrincipal — confirms user still exists in the DB
                UserPrincipal principal = (UserPrincipal) userDetailsService.loadUserByUsername(email);

                if (jwtUtil.isValid(token, principal)) {
                    // Build an Authentication object.
                    // credentials = null → we don't need the password after JWT validation
                    var auth = new UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities());

                    // Attach HTTP request metadata (IP, session) — useful for auditing
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    // Store in SecurityContext → this request is now authenticated
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    // Enrich MDC → userId appears in all log lines for this request
                    MDC.put("userId", principal.getId().toString());
                }
            }
        } catch (Exception ignored) {
            // Any token error (expired, bad signature, malformed) → don't authenticate
            // Spring Security returns 401 for protected routes
        }

        try {
            chain.doFilter(request, response);
        } finally {
            // ALWAYS clear userId from MDC — threads are reused and must be clean
            MDC.remove("userId");
        }
    }
}
