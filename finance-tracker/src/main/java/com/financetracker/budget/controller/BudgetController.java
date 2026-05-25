package com.financetracker.budget.controller;

import com.financetracker.auth.security.UserPrincipal;
import com.financetracker.budget.dto.*;
import com.financetracker.budget.service.BudgetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * TUTORIAL: Budget Controller
 * ----------------------------
 * Four endpoints covering the budget lifecycle:
 *   POST   /api/v1/budgets          — create or update a budget (upsert)
 *   GET    /api/v1/budgets          — list all budgets for the user
 *   DELETE /api/v1/budgets/{id}     — remove a budget
 *   GET    /api/v1/budgets/alerts   — check spend vs limit for a given month
 *
 * NOTE ON POST for UPSERT:
 *   Strictly speaking, an idempotent upsert should be PUT.
 *   We use POST here for simplicity — the client doesn't need to know the ID
 *   upfront (it's identified by category + month + year, not by DB id).
 *   This is a pragmatic choice; document it in your Swagger description.
 *
 * /alerts ENDPOINT:
 *   Returns the computed alert status for every budget in a given month.
 *   Each alert shows limit, actual spend, remaining amount, overBudget flag,
 *   and percentUsed. This is the endpoint a dashboard would poll to show
 *   the user how they're tracking against their goals.
 */
@RestController
@RequestMapping("/api/v1/budgets")
@RequiredArgsConstructor
@Tag(name = "Budgets", description = "Monthly category spending limits and over-budget alerts")
@SecurityRequirement(name = "bearerAuth")
public class BudgetController {

    private final BudgetService budgetService;

    @PostMapping
    @Operation(summary = "Create or update a monthly budget for a category",
               description = "Upsert: if a budget already exists for this category/month/year it is updated")
    public ResponseEntity<BudgetResponse> createOrUpdate(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(budgetService.createOrUpdate(principal.getId(), request));
    }

    @GetMapping
    @Operation(summary = "List all budgets for the authenticated user")
    public ResponseEntity<List<BudgetResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(budgetService.findAll(principal.getId()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a budget by ID")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        budgetService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/alerts")
    @Operation(summary = "Budget alerts — actual spend vs limit for each category in the given month")
    public ResponseEntity<BudgetAlertResponse> alerts(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam int month,
            @RequestParam int year) {
        return ResponseEntity.ok(budgetService.getAlerts(principal.getId(), month, year));
    }
}
