package com.financetracker.report.controller;

import com.financetracker.auth.security.UserPrincipal;
import com.financetracker.report.dto.MonthlySummaryResponse;
import com.financetracker.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * TUTORIAL: Report Controller — Read-Only Aggregation
 * -----------------------------------------------------
 * A single endpoint that returns the monthly financial summary.
 *
 * QUERY PARAMS vs PATH VARIABLES:
 *   /api/v1/reports/summary?month=4&year=2026  ← query params (we use this)
 *   /api/v1/reports/2026/4/summary             ← path variables (alternative)
 *
 *   Query params are conventional for filter/search operations because:
 *   - They're optional by nature (easier to add defaults later)
 *   - They communicate "these are filter inputs", not "this identifies a resource"
 *   - They're what developers expect on read/aggregate endpoints
 *
 * EXTENDING THIS CONTROLLER:
 *   Good candidates for future endpoints here:
 *     GET /api/v1/reports/yearly-trend  → income vs expenses per month for a year
 *     GET /api/v1/reports/net-worth     → cumulative balance across all time
 *     GET /api/v1/reports/top-categories → highest spending categories of all time
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Aggregated financial summaries")
@SecurityRequirement(name = "bearerAuth")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/summary")
    @Operation(summary = "Monthly financial summary",
               description = "Returns total income, expenses, net balance, and per-category expense breakdown")
    public ResponseEntity<MonthlySummaryResponse> summary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam int month,
            @RequestParam int year) {
        return ResponseEntity.ok(
            reportService.getMonthlySummary(principal.getId(), month, year));
    }
}
