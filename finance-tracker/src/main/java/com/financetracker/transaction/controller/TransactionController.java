package com.financetracker.transaction.controller;

import com.financetracker.auth.security.UserPrincipal;
import com.financetracker.transaction.dto.*;
import com.financetracker.transaction.entity.TransactionType;
import com.financetracker.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

/**
 * TUTORIAL: Transaction Controller — CRUD + Export
 * -------------------------------------------------
 * Five endpoints covering the full transaction lifecycle plus CSV export.
 * All require authentication (JWT Bearer token enforced by SecurityConfig).
 *
 * @AuthenticationPrincipal UserPrincipal principal:
 *   Spring injects the UserPrincipal set by JwtAuthFilter into the SecurityContext.
 *   We cast it directly to UserPrincipal (not generic UserDetails) because our
 *   UserDetailsService returns UserPrincipal — giving us principal.getId() cleanly.
 *   We pass ONLY the userId to the service, not the full principal.
 *   The service layer should not know about HTTP or Spring Security.
 *
 * @PageableDefault:
 *   Spring automatically maps these query parameters to a Pageable object:
 *     ?page=0      → page number (0-indexed)
 *     ?size=20     → items per page
 *     ?sort=date,desc → sort field and direction
 *   @PageableDefault provides fallback values when the client omits them.
 *   The Pageable is passed directly to the repository which adds LIMIT/OFFSET to the SQL.
 *
 * @DateTimeFormat(iso = DATE):
 *   Tells Spring how to parse the date string from the query parameter.
 *   Without this, "2026-04-01" would fail to deserialise into LocalDate.
 *   ISO format: YYYY-MM-DD.
 *
 * CSV EXPORT ENDPOINT:
 *   Returns byte[] with Content-Disposition: attachment header.
 *   The browser sees this header and downloads the file instead of displaying it.
 *   Content-Type: text/csv tells the OS what application to open it with.
 *   This is standard for file download endpoints — no third-party library needed.
 */
@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Create, read, update, delete income and expense records")
@SecurityRequirement(name = "bearerAuth")
public class TransactionController {

    private final TransactionService transactionService;

    /** POST /api/v1/transactions — returns 201 Created with the saved transaction. */
    @PostMapping
    @Operation(summary = "Add a new income or expense")
    public ResponseEntity<TransactionResponse> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(transactionService.create(principal.getId(), request));
    }

    /**
     * GET /api/v1/transactions — paginated list with optional filters.
     *
     * All query parameters are optional — omit any to skip that filter:
     *   ?type=EXPENSE
     *   ?category=food
     *   ?from=2026-04-01&to=2026-04-30
     *   ?page=0&size=10&sort=amount,desc
     */
    @GetMapping
    @Operation(summary = "List transactions — filterable by type, category, date range")
    public ResponseEntity<Page<TransactionResponse>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(
            transactionService.findAll(principal.getId(), type, category, from, to, pageable));
    }

    /** GET /api/v1/transactions/{id} — returns 404 if not found or belongs to another user. */
    @GetMapping("/{id}")
    @Operation(summary = "Get a single transaction by ID")
    public ResponseEntity<TransactionResponse> getById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(transactionService.findById(principal.getId(), id));
    }

    /**
     * PUT /api/v1/transactions/{id} — full replacement (not partial update).
     * Client sends the complete updated transaction body.
     * PATCH (partial update) would require different handling — simpler to use PUT here.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Update an existing transaction (replaces all fields)")
    public ResponseEntity<TransactionResponse> update(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody TransactionRequest request) {
        return ResponseEntity.ok(transactionService.update(principal.getId(), id, request));
    }

    /**
     * DELETE /api/v1/transactions/{id} — returns 204 No Content.
     * 204 (not 200) because the resource is gone — there's nothing to put in the body.
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a transaction")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        transactionService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/v1/transactions/export?month=4&year=2026
     * Downloads a CSV file of all transactions for the given month.
     * Content-Disposition: attachment triggers browser file download.
     */
    @GetMapping("/export")
    @Operation(summary = "Download transactions as CSV for a given month")
    public ResponseEntity<byte[]> export(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam int month,
            @RequestParam int year) {
        byte[] csv = transactionService.exportCsv(principal.getId(), month, year);
        return ResponseEntity.ok()
            .header("Content-Disposition",
                "attachment; filename=transactions-" + year + "-" + month + ".csv")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(csv);
    }
}
