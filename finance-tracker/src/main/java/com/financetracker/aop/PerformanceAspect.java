package com.financetracker.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

/**
 * TUTORIAL: Performance Monitoring Aspect
 * ----------------------------------------
 * A dedicated aspect for detecting slow database queries.
 * Monitors every repository method and logs a WARNING if it takes
 * longer than 500ms — a signal that an index is missing or a query
 * needs optimisation.
 *
 * WHY A SEPARATE ASPECT FROM LoggingAspect?
 *   Single Responsibility Principle:
 *     LoggingAspect     → general method tracing (entry, timing, errors)
 *     PerformanceAspect → slow-query detection on the repository layer
 *
 *   Having separate aspects means you can:
 *   - Enable/disable each independently in different environments
 *   - Set different thresholds per environment (lower in prod, higher in dev)
 *   - Easily extend PerformanceAspect to emit metrics (Micrometer/Prometheus)
 *     without touching the logging concern
 *
 * POINTCUT: repository layer only.
 *   Spring Data repositories are interface-based, but Spring generates
 *   concrete proxy implementations at runtime. AOP works on these proxies
 *   even though our interfaces have no implementation code.
 *
 * THRESHOLD (500ms):
 *   Arbitrary but sensible default for a web application.
 *   Any query that takes >500ms on a personal finance app with modest data
 *   almost certainly has a missing index or a cartesian join.
 *   In production, tune this based on your p95 latency baseline.
 *   Queries that consistently appear in the SLOW log → add an index
 *   in a new Flyway migration file.
 *
 * ASPECT ORDERING:
 *   Both LoggingAspect and PerformanceAspect apply to overlapping join points
 *   (services are also monitored by LoggingAspect). Spring applies them in
 *   unspecified order unless you add @Order(n). These aspects are independent
 *   so ordering doesn't matter here — both run and both complete.
 */
@Aspect
@Component
@Slf4j
public class PerformanceAspect {

    /** Log a WARNING for any repository call exceeding this threshold. */
    private static final long SLOW_QUERY_THRESHOLD_MS = 500L;

    /** Matches all methods in all repository interfaces under any *.repository package. */
    @Pointcut("execution(* com.financetracker.*.repository.*.*(..))")
    public void repositoryMethods() {}

    /**
     * @Around advice on all repository methods.
     *
     * For every DB call:
     *   1. Record start time
     *   2. Run the real method (proceed)
     *   3. Compute elapsed time
     *   4. Log WARN if slow (> threshold), DEBUG otherwise
     *   5. Re-throw any exception (never suppress)
     *
     * By wrapping ALL repository methods, any future repository added to the
     * project automatically benefits from this monitoring — zero extra code.
     */
    @Around("repositoryMethods()")
    public Object monitorPerformance(ProceedingJoinPoint jp) throws Throwable {
        String method = jp.getSignature().getDeclaringType().getSimpleName()
                      + "." + jp.getSignature().getName() + "()";

        long   start   = System.currentTimeMillis();
        Object result  = jp.proceed();   // run the actual DB call
        long   elapsed = System.currentTimeMillis() - start;

        if (elapsed > SLOW_QUERY_THRESHOLD_MS) {
            log.warn("[PERF] SLOW QUERY — {} took {}ms (threshold: {}ms)",
                method, elapsed, SLOW_QUERY_THRESHOLD_MS);
        } else {
            log.debug("[PERF] {} completed in {}ms", method, elapsed);
        }

        return result;
    }
}
