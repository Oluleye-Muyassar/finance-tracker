package com.financetracker.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.*;
import io.swagger.v3.oas.models.security.*;
import org.springframework.context.annotation.*;

/**
 * TUTORIAL: OpenAPI / Swagger Configuration
 * ------------------------------------------
 * SpringDoc automatically reads your @RestController classes and generates
 * an OpenAPI 3.0 specification. This config adds metadata and the JWT
 * security scheme on top of that auto-generated spec.
 *
 * TWO THINGS THIS PROVIDES:
 *   /v3/api-docs        → raw OpenAPI JSON spec (machine-readable)
 *   /swagger-ui.html    → interactive browser UI (human-readable, testable)
 *
 * THE BEARER AUTH SCHEME:
 *   Without declaring "bearerAuth" here, Swagger UI has no way to know
 *   your API uses JWT. Declaring it here lets controllers reference it with:
 *     @SecurityRequirement(name = "bearerAuth")
 *   which adds a lock icon in the UI and automatically includes the
 *   Authorization header when you test from the browser.
 *
 * HOW TO USE SWAGGER UI:
 *   1. Open http://localhost:8080/swagger-ui.html
 *   2. POST /api/v1/auth/register → copy the "accessToken" from the response
 *   3. Click the "Authorize" button (top right)
 *   4. Enter: Bearer <your-access-token>
 *   5. All protected endpoints now include the header automatically
 *   6. When the access token expires → POST /api/v1/auth/refresh → re-authorize
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Finance Tracker API")
                .description("""
                    A personal finance REST API built with Spring Boot 3, Spring Security, JWT, AOP, and Caffeine cache.
                    
                    AUTHENTICATION FLOW:
                    1. POST /api/v1/auth/register  → get accessToken (15 min) + refreshToken (30 days)
                    2. Click Authorize → enter: Bearer <accessToken>
                    3. When access token expires → POST /api/v1/auth/refresh with the refreshToken
                    4. On logout → POST /api/v1/auth/logout (revokes refresh token)
                    
                    VERSIONING:
                    All endpoints are under /api/v1/ — breaking changes will increment to /api/v2/.
                    """)
                .version("1.0.0"))
            .components(new Components()
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("Paste the accessToken from /api/v1/auth/login here")));
    }
}
