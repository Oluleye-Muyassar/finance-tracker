package com.financetracker.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.UUID;

/**
 * TUTORIAL: Correlation IDs for Request Tracing
 * -----------------------------------------------
 * In a production system, many requests are processed concurrently.
 * Without a correlation ID, log lines from different requests are interleaved
 * and it's impossible to trace a single user action through the logs.
 *
 * WHAT IS A CORRELATION ID?
 *   A unique identifier assigned to each HTTP request.
 *   Every log line generated during that request carries this ID.
 *   When a user reports "it failed at 2:30 PM", you can search:
 *     correlationId="abc-123-..."  in your log aggregator
 *   and see EVERY log line from that request — controller, service, repository,
 *   AOP aspects, JwtAuthFilter — all of it, in sequence.
 *
 * MDC (Mapped Diagnostic Context):
 *   A thread-local Map<String, String> that Logback reads for every log statement.
 *   Values in MDC are automatically included in every log line for this thread.
 *   logback-spring.xml tells the Logstash encoder to include "correlationId" and "userId".
 *
 * MICROSERVICE CHAINING:
 *   If Service A calls Service B, A includes the correlationId in the request header.
 *   B reads it and uses the SAME correlationId (not generating a new one).
 *   This creates a trace that spans multiple services — invaluable for debugging.
 *   We support this: if X-Correlation-ID is already in the request, we reuse it.
 *
 * RESPONSE HEADER:
 *   We echo the correlationId back to the client in X-Correlation-ID.
 *   When a user reports an error, they can share the correlation ID from the
 *   response headers → you find the exact log entry immediately.
 *
 * @Order(2) — runs after RateLimitFilter (@Order 1) but before JwtAuthFilter.
 *   Every request gets a correlation ID, even ones that are rate-limited.
 *
 * CRITICAL: MDC.remove() in finally block.
 *   Servlet containers (Tomcat) use thread pools — threads are REUSED.
 *   If we don't clear MDC after the request, the next request on this thread
 *   inherits the previous request's correlationId. Always clean up in finally.
 */
@Component
@Order(2)
public class CorrelationIdFilter implements Filter {

    private static final String HEADER  = "X-Correlation-ID";
    private static final String MDC_KEY = "correlationId";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest  request  = (HttpServletRequest)  req;
        HttpServletResponse response = (HttpServletResponse) res;

        // Honour incoming correlation ID (microservice chaining) or generate a new one
        String correlationId = request.getHeader(HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        MDC.put(MDC_KEY, correlationId);              // → appears in all log lines
        response.setHeader(HEADER, correlationId);    // → echo back to client

        try {
            chain.doFilter(req, res);
        } finally {
            MDC.remove(MDC_KEY);   // MUST clear — this thread will serve another request next
        }
    }
}
