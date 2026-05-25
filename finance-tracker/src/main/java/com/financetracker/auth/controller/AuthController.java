package com.financetracker.auth.controller;

import com.financetracker.auth.dto.*;
import com.financetracker.auth.security.UserPrincipal;
import com.financetracker.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * TUTORIAL: REST Controller — Authentication Endpoints
 * ------------------------------------------------------
 * Controllers are the HTTP entry point. Their responsibilities are:
 *   1. Receive the HTTP request and deserialise the JSON body
 *   2. Validate the request body (@Valid)
 *   3. Delegate to the service layer
 *   4. Wrap the result in a ResponseEntity with the correct HTTP status
 *
 * Controllers should be THIN — no business logic here.
 * If you see an if-statement in a controller, it probably belongs in the service.
 *
 * @RestController — shorthand for @Controller + @ResponseBody.
 *   @ResponseBody means every method return value is automatically serialised
 *   to JSON by Jackson. No need to call ObjectMapper manually.
 *
 * @RequestMapping("/api/v1/auth") — all routes in this controller are prefixed.
 *   /api    → namespace for all API routes (separates from /swagger-ui, /actuator)
 *   /v1     → version prefix — if we break the API later, clients on /v1 still work
 *   /auth   → feature namespace
 *
 * @Valid on @RequestBody:
 *   Triggers Bean Validation. If any constraint fails (e.g. bad email format,
 *   password too short), Spring throws MethodArgumentNotValidException
 *   → GlobalExceptionHandler catches it → returns 400 with the error message.
 *
 * ResponseEntity.status(201).body(...) vs ResponseEntity.ok(...):
 *   201 Created — correct for resource creation (register)
 *   200 OK      — correct for read/action operations (login, refresh, logout)
 *   Using the wrong code confuses API clients and breaks REST conventions.
 *
 * @AuthenticationPrincipal on logout:
 *   Spring injects the UserPrincipal stored in the SecurityContext by JwtAuthFilter.
 *   We pass only principal.getId() to the service — the service shouldn't need
 *   to know about HTTP or Spring Security.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Register, login, refresh tokens, and logout")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Register a new account", description = "Returns an access token (15 min) and refresh token (30 days)")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password", description = "Returns an access token and refresh token")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Get a new access token using the refresh token",
               description = "Old refresh token is revoked; a new token pair is returned (rotation)")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the refresh token",
               description = "The client should also discard the access token locally. It expires naturally in 15 min.")
    public ResponseEntity<MessageResponse> logout(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.logout(principal.getId()));
    }
}
