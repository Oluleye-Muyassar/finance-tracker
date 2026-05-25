package com.financetracker.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;
import java.util.Arrays;

/**
 * TUTORIAL: Aspect-Oriented Programming (AOP)
 * ---------------------------------------------
 * AOP lets you inject cross-cutting concerns (logging, timing, security,
 * transactions) into methods WITHOUT modifying those methods. The service
 * code stays focused on business logic; the "plumbing" is woven in separately.
 *
 * CORE CONCEPTS:
 *
 *   Aspect     — this class. The module containing cross-cutting logic.
 *
 *   Join Point — a point in execution where advice CAN run.
 *                In Spring AOP: every public method call is a join point.
 *
 *   Pointcut   — an expression that SELECTS which join points to intercept.
 *                We use AspectJ expression language:
 *                  execution(* com.financetracker.*.service.*.*(..))
 *                  ↑ any return type
 *                     ↑ any class directly under *.service package
 *                                                  ↑ any method name
 *                                                     ↑ any arguments
 *
 *   Advice     — WHAT to do at a matched join point:
 *     @Before         — runs before the method; can't stop execution
 *     @After          — runs after (success OR exception)
 *     @AfterReturning — runs only on SUCCESS; can see the return value
 *     @AfterThrowing  — runs only on EXCEPTION; can see the exception
 *     @Around         — wraps the method; YOU call proceed() to run it
 *                       Most powerful: can measure time, modify args,
 *                       modify return value, suppress exceptions
 *
 * HOW SPRING IMPLEMENTS AOP:
 *   Spring wraps your bean in a JDK dynamic proxy (interface-based) or
 *   CGLIB proxy (class-based). When you call transactionService.create(),
 *   you're actually calling the PROXY, which runs the advice chain, which
 *   calls proceed(), which calls the real create(). Transparent to callers.
 *
 * @Slf4j (Lombok) — injects a static `log` field backed by SLF4J/Logback.
 *   Because MDC already contains correlationId (CorrelationIdFilter) and
 *   userId (JwtAuthFilter), every log line here is automatically tagged
 *   with both — zero extra code in this class.
 *
 * @Pointcut on a void method:
 *   Declares a named pointcut that can be referenced by multiple advice methods.
 *   Avoids repeating the expression string everywhere — DRY principle.
 */
@Aspect
@Component
@Slf4j
public class LoggingAspect {

    /**
     * Matches all public methods in all service classes.
     * Declaring it as a named @Pointcut lets @Before, @Around, and
     * @AfterThrowing all reference it by name.
     */
    @Pointcut("execution(* com.financetracker.*.service.*.*(..))")
    public void serviceMethods() {}

    /**
     * @Before — logs method entry with arguments.
     *
     * JoinPoint gives us:
     *   getSignature()  → method name + declaring class
     *   getArgs()       → array of actual argument values
     *
     * NOTE ON LOGGING ARGS IN PRODUCTION:
     *   joinPoint.getArgs() may contain sensitive data (emails, amounts).
     *   In a stricter production setup you'd redact PII fields.
     *   Here we log everything for learning purposes.
     */
    @Before("serviceMethods()")
    public void logEntry(JoinPoint jp) {
        log.debug("[AOP] → {}.{}() args={}",
            jp.getSignature().getDeclaringType().getSimpleName(),
            jp.getSignature().getName(),
            Arrays.toString(jp.getArgs()));
    }

    /**
     * @Around — measures execution time for every service method.
     *
     * ProceedingJoinPoint is a special JoinPoint for @Around only.
     * jp.proceed() is the call that actually runs the real method.
     * We record time before and after — impossible with @Before + @After
     * because they run in separate methods with no shared state.
     *
     * If proceed() throws, we re-throw after logging — never suppress.
     * This aspect is OBSERVATIONAL ONLY; it doesn't change behaviour.
     */
    @Around("serviceMethods()")
    public Object logTime(ProceedingJoinPoint jp) throws Throwable {
        String cls    = jp.getSignature().getDeclaringType().getSimpleName();
        String method = jp.getSignature().getName();
        long   start  = System.currentTimeMillis();

        try {
            Object result = jp.proceed();   // run the real method
            log.debug("[AOP] {}.{}() completed in {}ms", cls, method,
                System.currentTimeMillis() - start);
            return result;
        } catch (Throwable ex) {
            log.warn("[AOP] {}.{}() failed after {}ms", cls, method,
                System.currentTimeMillis() - start);
            throw ex;   // always re-throw — don't swallow exceptions
        }
    }

    /**
     * @AfterThrowing — fires only when a service method throws.
     *
     * This runs BEFORE GlobalExceptionHandler processes the exception,
     * giving us a log entry at the source of the error.
     *
     * throwing = "ex" binds the thrown exception to the method parameter.
     * We log class name + message (not stack trace) at ERROR level.
     * Stack trace would be very verbose in logs — log it only when needed.
     */
    @AfterThrowing(pointcut = "serviceMethods()", throwing = "ex")
    public void logException(JoinPoint jp, Throwable ex) {
        log.error("[AOP] Exception in {}.{}() — {}: {}",
            jp.getSignature().getDeclaringType().getSimpleName(),
            jp.getSignature().getName(),
            ex.getClass().getSimpleName(),
            ex.getMessage());
    }
}
