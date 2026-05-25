package com.financetracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.financetracker.auth.security.*;
import com.financetracker.config.SecurityConfig;
import com.financetracker.transaction.controller.TransactionController;
import com.financetracker.transaction.dto.*;
import com.financetracker.transaction.entity.TransactionType;
import com.financetracker.transaction.service.TransactionService;
import com.financetracker.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TUTORIAL: Controller Tests — Authentication, Validation, and HTTP Status Codes
 * --------------------------------------------------------------------------------
 * These tests verify the HTTP layer of TransactionController without hitting the DB.
 *
 * @WithMockUser:
 *   Simulates an authenticated user in the SecurityContext.
 *   Without this, every test would get 401 because there's no JWT in the request.
 *   @WithMockUser bypasses the JwtAuthFilter and sets up a fake authenticated user.
 *   We use it on tests that need to reach the controller (validation tests).
 *   We DON'T use it on the 401 test — that test specifically verifies unauthenticated rejection.
 *
 * JavaTimeModule:
 *   Jackson needs this module to serialise/deserialise Java 8+ date/time types.
 *   (LocalDate, LocalDateTime, etc.)
 *   Without it, Jackson throws an error when serialising TransactionRequest.
 *   Spring Boot auto-configures this for the real app, but in @WebMvcTest we must
 *   configure the ObjectMapper manually.
 *
 * WHAT THESE TESTS VERIFY:
 *   - 401 without a token        → security is active and working
 *   - 400 on negative amount     → @Positive validation fires correctly
 *   - 400 on blank category      → @NotBlank validation fires correctly
 *   - 200 on valid request       → happy path reaches service and returns correctly
 *
 * WHAT THESE TESTS DON'T VERIFY (covered by integration tests):
 *   - Actual DB operations
 *   - Cache behaviour
 *   - Cross-user security (tested in integration test)
 */
@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class, JwtUtil.class, JwtAuthFilter.class})
class TransactionControllerTest {

    @Autowired MockMvc            mockMvc;
    @MockBean  TransactionService transactionService;
    @MockBean  UserRepository     userRepository;
    @MockBean  RefreshTokenRepository refreshTokenRepository;

    // Register JavaTimeModule so ObjectMapper handles LocalDate correctly
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void create_returns401_whenNoTokenProvided() throws Exception {
        // No @WithMockUser → SecurityContext is empty → 401 expected
        mockMvc.perform(post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":100,\"type\":\"EXPENSE\",\"category\":\"food\",\"date\":\"2026-04-01\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser  // simulates authenticated user for validation tests
    void create_returns400_whenAmountIsNegative() throws Exception {
        var req = new TransactionRequest(
            new BigDecimal("-10"), TransactionType.EXPENSE, "food", null, LocalDate.now());

        mockMvc.perform(post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void create_returns400_whenCategoryIsBlank() throws Exception {
        var req = new TransactionRequest(
            new BigDecimal("50"), TransactionType.EXPENSE, "", null, LocalDate.now());

        mockMvc.perform(post("/api/v1/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void list_returns200_withEmptyPageResult() throws Exception {
        // Configure mock service to return an empty page
        when(transactionService.findAll(any(), any(), any(), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/v1/transactions"))
            .andExpect(status().isOk());
    }
}
