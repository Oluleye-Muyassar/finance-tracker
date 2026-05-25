package com.financetracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.financetracker.auth.controller.AuthController;
import com.financetracker.auth.dto.*;
import com.financetracker.auth.security.*;
import com.financetracker.auth.service.AuthService;
import com.financetracker.config.SecurityConfig;
import com.financetracker.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TUTORIAL: Controller Slice Tests with @WebMvcTest
 * ---------------------------------------------------
 * @WebMvcTest is a "slice test" — it loads ONLY the web layer:
 *   - The specified controller (AuthController)
 *   - Spring MVC infrastructure (DispatcherServlet, filters, message converters)
 *   - Spring Security filter chain
 *
 * It does NOT load:
 *   - Services (replaced with @MockBean)
 *   - Repositories (replaced with @MockBean)
 *   - Database
 *   - Cache
 *   - AOP aspects
 *
 * WHY BOTHER WITH THESE WHEN WE HAVE INTEGRATION TESTS?
 *   Controller tests are FAST (no DB startup) and PRECISE.
 *   They verify:
 *   - HTTP status codes are correct for each scenario
 *   - @Valid validation rejects bad input with 400 (not 500)
 *   - Security rejects unauthenticated requests with 401
 *   - JSON response shape is correct
 *   These are HTTP-layer concerns — integration tests cover the full flow
 *   but don't isolate these specific behaviours as cleanly.
 *
 * @Import({SecurityConfig.class, JwtUtil.class, JwtAuthFilter.class}):
 *   @WebMvcTest doesn't load @Configuration classes by default.
 *   We must import SecurityConfig so the security filter chain is active.
 *   Without it, every request would pass without authentication checks.
 *
 * @MockBean:
 *   Creates a Mockito mock AND registers it as a Spring bean.
 *   Different from @Mock (which just creates a Mockito mock without Spring context).
 *   Any Spring component that @Autowires AuthService gets this mock.
 *
 * MockMvc:
 *   A test HTTP client that invokes the DispatcherServlet directly in-memory.
 *   No actual HTTP connections, no port binding — fast and precise.
 *   .perform(post("/api/v1/auth/register")...) → sends a fake HTTP request
 *   .andExpect(status().isCreated())           → asserts the response
 *   .andExpect(jsonPath("$.accessToken")...)   → asserts JSON body fields
 */
@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtUtil.class, JwtAuthFilter.class})
class AuthControllerTest {

    @Autowired MockMvc     mockMvc;
    @MockBean  AuthService authService;
    @MockBean  UserRepository userRepository;
    @MockBean  RefreshTokenRepository refreshTokenRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void register_returns201_withValidRequest() throws Exception {
        var response = new AuthResponse("access-token", "refresh-token", "jane@test.com", "Jane", 900000L);
        when(authService.register(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(
                    new RegisterRequest("Jane", "jane@test.com", "password123"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").value("access-token"))
            .andExpect(jsonPath("$.refreshToken").value("refresh-token"))
            .andExpect(jsonPath("$.email").value("jane@test.com"));
    }

    @Test
    void register_returns400_whenEmailInvalid() throws Exception {
        // @Valid should reject "not-an-email" — service should never be called
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Jane\",\"email\":\"not-an-email\",\"password\":\"password123\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void register_returns400_whenPasswordTooShort() throws Exception {
        // @Size(min=8) should reject "short"
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Jane\",\"email\":\"jane@test.com\",\"password\":\"short\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void register_returns400_whenNameBlank() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\",\"email\":\"jane@test.com\",\"password\":\"password123\"}"))
            .andExpect(status().isBadRequest());
    }
}
