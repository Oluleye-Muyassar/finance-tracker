package dev.tutorial.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.tutorial.finance.auth.AuthService;
import dev.tutorial.finance.category.Category;
import dev.tutorial.finance.category.CategoryRepository;
import dev.tutorial.finance.transaction.CreateTransactionRequest;
import dev.tutorial.finance.transaction.TransactionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = "app.messaging.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class FinanceTrackerIntegrationTest {
    @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired AuthService auth;
    @Autowired TransactionService transactions;
    @Autowired CategoryRepository categories;
    @Autowired JwtDecoder decoder;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Value("${app.metrics.token}") String metricsToken;

    @Test
    void refreshTokenRotatesAndCannotBeReplayed() {
        var username = "refresh-" + UUID.randomUUID();
        var first = auth.register(username, "secure-password-123");
        assertThat(auth.login(username, "secure-password-123").accessToken()).isNotBlank();

        var replacement = auth.refresh(first.refreshToken());
        assertThat(replacement.refreshToken()).isNotEqualTo(first.refreshToken());

        assertThatThrownBy(() -> auth.refresh(first.refreshToken()))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void categoriesDetailsAndTotalsStayOwnerScoped() throws Exception {
        var alice = auth.register("alice-" + UUID.randomUUID(), "secure-password-123");
        var bob = auth.register("bob-" + UUID.randomUUID(), "secure-password-123");
        var aliceId = decoder.decode(alice.accessToken()).getSubject();
        var bobId = decoder.decode(bob.accessToken()).getSubject();

        var category = categories.save(new Category(aliceId, "Food"));
        var saved = transactions.create(aliceId, new CreateTransactionRequest(
            new BigDecimal("125.00"), "NGN", "Lunch", LocalDate.now(), category.getId()));

        assertThat(jdbc.queryForObject("select count(*) from outbox_events where aggregate_id = ?",
            Long.class, saved.id())).isEqualTo(1L);
        assertThat(transactions.list(bobId, PageRequest.of(0, 20)).getTotalElements()).isZero();
        assertThat(transactions.get(aliceId, saved.id()).categoryName()).isEqualTo("Food");
        assertThatThrownBy(() -> transactions.create(bobId, new CreateTransactionRequest(
            new BigDecimal("1.00"), "NGN", "Cross owner", LocalDate.now(), category.getId())))
            .isInstanceOf(RuntimeException.class);

        mvc.perform(get("/api/transactions/" + saved.id()))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/transactions/" + saved.id())
                .header("Authorization", "Bearer " + bob.accessToken()))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/transactions/" + saved.id())
                .header("Authorization", "Bearer " + alice.accessToken()))
            .andExpect(status().isOk());
    }

    @Test
    void conflictReasonReachesTheClient() throws Exception {
        var body = "{\"username\":\"dup-" + UUID.randomUUID() + "\",\"password\":\"secure-password-123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated());
        var response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isConflict())
            .andReturn().getResponse().getContentAsString();
        assertThat(response).contains("Username is already registered");
    }

    @Test
    void transactionListIgnoresNothingAndRejectsUnknownSortFields() throws Exception {
        var user = auth.register("sort-" + UUID.randomUUID(), "secure-password-123");
        var bearer = "Bearer " + user.accessToken();
        mvc.perform(get("/api/transactions").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(get("/api/transactions?sort=ownerId,asc").header("Authorization", bearer))
            .andExpect(status().isBadRequest());
    }

    @Test
    void metricsNeedTheMetricsTokenNotAUserJwt() throws Exception {
        var user = auth.register("metrics-" + UUID.randomUUID(), "secure-password-123");
        var withUserJwt = mvc.perform(get("/actuator/prometheus")
                .header("Authorization", "Bearer " + user.accessToken()))
            .andReturn().getResponse().getStatus();
        assertThat(withUserJwt).isIn(401, 403);

        var withMetricsToken = mvc.perform(get("/actuator/prometheus")
                .header("Authorization", "Bearer " + metricsToken))
            .andReturn().getResponse().getStatus();
        assertThat(withMetricsToken).isNotIn(401, 403);

        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
