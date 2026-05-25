package com.financetracker.config;

import io.github.bucket4j.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TUTORIAL: Rate Limiting with Bucket4j
 * ---------------------------------------
 * Rate limiting prevents brute-force attacks on authentication endpoints.
 * Without it, an attacker can try millions of password combinations per second.
 *
 * WHY ONLY RATE-LIMIT /api/v1/auth/**?
 *   Login brute-forcing is the primary attack vector for auth endpoints.
 *   Other endpoints require a valid JWT — an attacker without a token can't
 *   do anything useful on those routes, so rate-limiting them adds overhead
 *   without meaningful security benefit.
 *
 * TOKEN BUCKET ALGORITHM (Bucket4j):
 *   Imagine a bucket that holds tokens (e.g. 10 tokens).
 *   Each request consumes 1 token.
 *   Tokens refill at a fixed rate (e.g. 10 per minute = 1 per 6 seconds).
 *   When the bucket is empty → request is rejected (429).
 *   When tokens are available → request is allowed.
 *
 *   This naturally handles bursts (10 requests in 1 second is fine) while
 *   preventing sustained high-rate attacks (the 11th request in 1 second fails).
 *
 * PER-IP BUCKETING:
 *   ConcurrentHashMap gives each IP its own independent bucket.
 *   One attacker's rate limit doesn't affect other users.
 *   ConcurrentHashMap is thread-safe — multiple threads can read/write safely.
 *   computeIfAbsent() is atomic — no race condition creating buckets.
 *
 * X-Forwarded-For HEADER:
 *   Behind a reverse proxy (nginx, Railway, Render, Cloudflare), the actual
 *   client IP is in X-Forwarded-For, not request.getRemoteAddr() (which would
 *   be the proxy's IP). We read X-Forwarded-For first and split on comma because
 *   it can contain a chain: "client-ip, proxy1-ip, proxy2-ip".
 *
 * @Order(1) — runs FIRST, before any other filter.
 *   Rate limiting should happen before we do any expensive work (JWT validation,
 *   DB queries). Reject invalid requests as early as possible.
 *
 * WHY WRITE TO RESPONSE DIRECTLY (not throw exception)?
 *   We're in a Servlet Filter, before Spring's DispatcherServlet.
 *   GlobalExceptionHandler only catches exceptions from Spring MVC (controllers).
 *   Filters must write their own responses. We write JSON manually to match
 *   the ErrorResponse shape clients expect.
 */
@Component
@Order(1)
@Slf4j
public class RateLimitFilter implements Filter {

    @Value("${app.rate-limit.auth-requests-per-minute:10}")
    private int requestsPerMinute;

    /** One Bucket per client IP address. ConcurrentHashMap for thread safety. */
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest servletRequest,
                         ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {

        HttpServletRequest  request  = (HttpServletRequest)  servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        // Only rate-limit authentication endpoints
        if (!request.getRequestURI().startsWith("/api/v1/auth/")) {
            chain.doFilter(request, response);
            return;
        }

        String clientIp = getClientIp(request);
        // computeIfAbsent: thread-safe "get or create" — no race condition
        Bucket bucket = buckets.computeIfAbsent(clientIp, this::newBucket);

        if (bucket.tryConsume(1)) {
            // Token available → request is allowed
            chain.doFilter(request, response);
        } else {
            // Bucket empty → rate limit exceeded
            log.warn("[RATE-LIMIT] IP {} exceeded auth rate limit ({}/min)", clientIp, requestsPerMinute);
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"status\":429,\"error\":\"Too Many Requests\"," +
                "\"message\":\"Too many attempts. Please wait before trying again.\"}");
        }
    }

    /** Creates a new token bucket for a given IP. Called once per unique IP. */
    private Bucket newBucket(String ip) {
        Bandwidth limit = Bandwidth.builder()
            .capacity(requestsPerMinute)
            .refillGreedy(requestsPerMinute, Duration.ofMinutes(1))
            .build();
        return Bucket.builder().addLimit(limit).build();
    }

    /** Reads the real client IP — handles reverse proxies via X-Forwarded-For. */
    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return (forwarded != null && !forwarded.isBlank())
            ? forwarded.split(",")[0].trim()   // first IP in the chain = original client
            : request.getRemoteAddr();
    }
}
