package dev.tutorial.finance.transaction;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
    private final TransactionService service;

    TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<TransactionResponse> create(
            @Valid @RequestBody CreateTransactionRequest request,
            Authentication authentication) {

        var response = service.create(authentication.getName(), request);

        return ResponseEntity
            .created(URI.create("/api/transactions/" + response.id()))
            .body(response);
    }

    @GetMapping
    Page<TransactionResponse> list(
            Authentication authentication,
            Pageable pageable,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) UUID categoryId) {

        return service.search(authentication.getName(), from, to, categoryId, pageable);
    }

    @GetMapping("/{id}")
    TransactionDetailResponse get(
            @PathVariable UUID id,
            Authentication authentication) {
        return service.get(authentication.getName(), id);
    }

    @GetMapping("/totals")
    List<TransactionService.CurrencySummary> totals(Authentication authentication) {

        return service.totals(authentication.getName());
    }
}
