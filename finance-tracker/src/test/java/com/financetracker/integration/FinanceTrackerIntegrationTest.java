package com.financetracker.integration;

import com.financetracker.auth.dto.*;
import com.financetracker.budget.dto.*;
import com.financetracker.report.dto.MonthlySummaryResponse;
import com.financetracker.transaction.dto.*;
import com.financetracker.transaction.entity.TransactionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

/**
 * TUTORIAL: Integration Testing with Testcontainers
 * ---------------------------------------------------
 * Integration tests verify that the entire application works together:
 * real HTTP → real Spring context → real PostgreSQL → real Flyway migrations.
 *
 * WHAT IS TESTCONTAINERS?
 *   A Java library that starts Docker containers programmatically during tests.
 *   We use it to spin up a REAL PostgreSQL container — not an H2 in-memory fake.
 *
 * WHY NOT H2 (in-memory DB)?
 *   H2 mimics SQL but has differences:
 *   - Our JPQL uses EXTRACT(MONTH FROM date) — PostgreSQL-specific syntax
 *   - H2 handles certain constraints and data types differently
 *   Testcontainers gives us the EXACT same PostgreSQL version as production.
 *   "Test what you ship."
 *
 * @SpringBootTest(webEnvironment = RANDOM_PORT):
 *   Starts the FULL Spring application on a random available port.
 *   All beans are real (no mocks). Flyway runs all migrations. Security is active.
 *   This is the closest you can get to production without deploying.
 *
 * @Container (static field):
 *   Testcontainers starts the PostgreSQL container ONCE before all tests
 *   in this class and stops it after all tests finish.
 *   Static = shared across all test methods (faster than one container per test).
 *
 * @DynamicPropertySource:
 *   Testcontainers assigns a random port when starting PostgreSQL.
 *   This method runs AFTER the container starts and BEFORE Spring context loads.
 *   It injects the container's dynamic JDBC URL, username, and password into
 *   Spring's datasource configuration, overriding application-test.yml.
 *
 * TestRestTemplate:
 *   A test-friendly HTTP client injected by Spring Boot.
 *   Automatically targets our random port.
 *   Deserialises JSON responses into Java types.
 *
 * @ActiveProfiles("test"):
 *   Loads application-test.yml (rate limit disabled, shorter token expiry).
 *
 * WHAT THESE TESTS COVER THAT UNIT TESTS CANNOT:
 *   - Full HTTP request → Spring Security → Controller → Service → DB round-trip
 *   - Flyway migrations ran correctly (schema matches entities)
 *   - JWT authentication works end-to-end (real tokens, real validation)
 *   - Cache eviction fires correctly after mutations
 *   - Cross-user security at the full stack level
 *   - Budget alerts correctly query real transaction data
 */
@SpringBootTest(webEnvironment = RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
class FinanceTrackerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
        .withDatabaseName("testdb")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired TestRestTemplate rest;

    // ── Full user journey ──────────────────────────────────────────────────

    @Test
    void fullFlow_register_addTransactions_budget_alerts_summary_csv() {
        // 1. Register → get token pair
        var reg = rest.postForEntity("/api/v1/auth/register",
            new RegisterRequest("John","john@example.com","securepass"), AuthResponse.class);
        assertThat(reg.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String accessToken  = reg.getBody().accessToken();
        String refreshToken = reg.getBody().refreshToken();
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();

        HttpHeaders h = bearer(accessToken);

        // 2. Add salary income
        var salary = rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("5000"),
                TransactionType.INCOME, "salary", "April salary", LocalDate.of(2026,4,1)), h),
            TransactionResponse.class);
        assertThat(salary.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(salary.getBody().amount()).isEqualByComparingTo("5000");

        // 3. Add rent expense
        rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("1200"),
                TransactionType.EXPENSE, "rent", "April rent", LocalDate.of(2026,4,1)), h),
            TransactionResponse.class);

        // 4. Add food expense
        rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("300"),
                TransactionType.EXPENSE, "food", "Groceries", LocalDate.of(2026,4,10)), h),
            TransactionResponse.class);

        // 5. Set food budget at 250 (less than actual spend of 300)
        var budget = rest.exchange("/api/v1/budgets", HttpMethod.POST,
            new HttpEntity<>(new BudgetRequest("food", new BigDecimal("250"), 4, 2026), h),
            BudgetResponse.class);
        assertThat(budget.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // 6. Check budget alerts — food should be over budget (300 > 250)
        var alerts = rest.exchange("/api/v1/budgets/alerts?month=4&year=2026",
            HttpMethod.GET, new HttpEntity<>(h), BudgetAlertResponse.class);
        assertThat(alerts.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(alerts.getBody().alerts()).hasSize(1);
        assertThat(alerts.getBody().alerts().get(0).overBudget()).isTrue();
        assertThat(alerts.getBody().alerts().get(0).spent()).isEqualByComparingTo("300");

        // 7. Monthly summary
        var summary = rest.exchange("/api/v1/reports/summary?month=4&year=2026",
            HttpMethod.GET, new HttpEntity<>(h), MonthlySummaryResponse.class);
        assertThat(summary.getBody().totalIncome()).isEqualByComparingTo("5000");
        assertThat(summary.getBody().totalExpenses()).isEqualByComparingTo("1500");
        assertThat(summary.getBody().balance()).isEqualByComparingTo("3500");
        assertThat(summary.getBody().expensesByCategory()).hasSize(2);

        // 8. CSV export — verify file is returned with correct content
        var csv = rest.exchange("/api/v1/transactions/export?month=4&year=2026",
            HttpMethod.GET, new HttpEntity<>(h), String.class);
        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csv.getBody()).contains("salary").contains("rent").contains("food");

        // 9. Refresh token flow — get new access token
        var refreshed = rest.postForEntity("/api/v1/auth/refresh",
            new RefreshRequest(refreshToken), AuthResponse.class);
        assertThat(refreshed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refreshed.getBody().accessToken()).isNotBlank();

        // 10. Logout — revoke refresh token
        var logout = rest.exchange("/api/v1/auth/logout",
            HttpMethod.POST, new HttpEntity<>(bearer(refreshed.getBody().accessToken())),
            MessageResponse.class);
        assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // ── Security scenarios ─────────────────────────────────────────────────

    @Test
    void register_returns409_onDuplicateEmail() {
        var req = new RegisterRequest("Dupe","dupe@example.com","password1");
        rest.postForEntity("/api/v1/auth/register", req, AuthResponse.class);
        assertThat(rest.postForEntity("/api/v1/auth/register", req, Object.class)
            .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void login_returns401_onWrongPassword() {
        rest.postForEntity("/api/v1/auth/register",
            new RegisterRequest("Alice","alice@example.com","correctpass"), AuthResponse.class);
        assertThat(rest.postForEntity("/api/v1/auth/login",
            new LoginRequest("alice@example.com","wrongpass"), Object.class)
            .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedRoute_returns401_withoutToken() {
        assertThat(rest.getForEntity("/api/v1/transactions", Object.class)
            .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void userCannotDeleteAnotherUsersTransaction() {
        String ownerToken   = registerAndGetToken("owner2@example.com",   "password1");
        String attackerToken = registerAndGetToken("attacker2@example.com","password2");

        // Owner creates a transaction
        var tx = rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("100"),
                TransactionType.EXPENSE, "food", null, LocalDate.now()), bearer(ownerToken)),
            TransactionResponse.class);

        // Attacker tries to delete owner's transaction → must get 404
        var del = rest.exchange("/api/v1/transactions/" + tx.getBody().id(),
            HttpMethod.DELETE, new HttpEntity<>(bearer(attackerToken)), Object.class);
        assertThat(del.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void filterByType_returnsOnlyMatchingTransactions() {
        String tok = registerAndGetToken("filter2@example.com","password1");
        HttpHeaders h = bearer(tok);

        rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("3000"),
                TransactionType.INCOME, "salary", null, LocalDate.now()), h),
            TransactionResponse.class);
        rest.exchange("/api/v1/transactions", HttpMethod.POST,
            new HttpEntity<>(new TransactionRequest(new BigDecimal("200"),
                TransactionType.EXPENSE, "food", null, LocalDate.now()), h),
            TransactionResponse.class);

        var res = rest.exchange("/api/v1/transactions?type=INCOME",
            HttpMethod.GET, new HttpEntity<>(h), String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).contains("INCOME");
        // EXPENSE transactions should not appear in the filtered result
        assertThat(res.getBody()).doesNotContain("EXPENSE");
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String registerAndGetToken(String email, String password) {
        return rest.postForEntity("/api/v1/auth/register",
            new RegisterRequest("User", email, password), AuthResponse.class)
            .getBody().accessToken();
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }
}
