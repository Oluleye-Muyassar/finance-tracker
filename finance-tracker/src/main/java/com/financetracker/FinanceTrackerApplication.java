package com.financetracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * TUTORIAL: Application Entry Point
 * -----------------------------------
 * Every Spring Boot application starts here. This class bootstraps the
 * entire application — wires all beans, starts the embedded Tomcat server,
 * runs Flyway migrations, and activates security.
 *
 * @SpringBootApplication combines three annotations:
 *   @SpringBootConfiguration  — marks this as a source of bean definitions
 *   @EnableAutoConfiguration  — tells Spring Boot to auto-configure based on
 *                               what's on the classpath. E.g.:
 *                               - jackson on classpath → configure JSON serialisation
 *                               - spring-security on classpath → activate security
 *                               - spring-data-jpa on classpath → configure JPA/Hibernate
 *   @ComponentScan            — scans this package and all sub-packages for
 *                               @Service, @Repository, @Controller, @Component etc.
 *
 * @EnableCaching
 *   Activates Spring's caching proxy infrastructure.
 *   Without this, @Cacheable and @CacheEvict annotations are silently ignored.
 *   With it, Spring wraps annotated beans in a proxy — on a @Cacheable call
 *   the proxy checks the cache first; if there's a hit it returns immediately
 *   without calling the real method at all.
 *
 * @EnableScheduling
 *   Activates the @Scheduled task executor.
 *   Used by RefreshTokenService.cleanupExpiredTokens() which runs nightly
 *   to purge old refresh tokens from the database.
 */
@SpringBootApplication
@EnableCaching
@EnableScheduling
public class FinanceTrackerApplication {
    public static void main(String[] args) {
        SpringApplication.run(FinanceTrackerApplication.class, args);
    }
}
