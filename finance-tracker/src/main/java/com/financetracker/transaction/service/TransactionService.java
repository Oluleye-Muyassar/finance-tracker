package com.financetracker.transaction.service;

import com.financetracker.exception.ResourceNotFoundException;
import com.financetracker.transaction.dto.*;
import com.financetracker.transaction.entity.*;
import com.financetracker.transaction.repository.TransactionRepository;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * TUTORIAL: Service Layer — Business Logic, Caching, and Security
 * ----------------------------------------------------------------
 * This service is the most important class to study — it demonstrates
 * several production patterns simultaneously.
 *
 * @Transactional EXPLAINED:
 *   A database transaction groups SQL statements into an atomic unit.
 *   Either ALL succeed, or NONE do (rollback on exception).
 *
 *   @Transactional          — read + write; commits on success, rolls back on any exception.
 *   @Transactional(readOnly = true) — signals Hibernate: no data will be modified.
 *     Benefits:
 *     - Hibernate skips "dirty checking" (comparing entity state to detect changes) → faster
 *     - Some DBs route read-only queries to read replicas automatically
 *     - Makes intent clear to future developers
 *
 * CACHING STRATEGY:
 *   @Cacheable — intercepts the method call. If the cache already has an entry
 *     for the computed key, it returns the cached value WITHOUT calling the method.
 *     The key expression uses Spring Expression Language (SpEL):
 *       "#userId + '-' + #type + ..."  → string concatenation of all filter params
 *     Different filter combinations produce different cache keys → separate entries.
 *
 *   @CacheEvict(allEntries = true) — clears ALL entries in the named caches.
 *     Called on create/update/delete because any mutation can affect multiple
 *     cached pages and filter combinations. It's simpler and safer to clear all
 *     than to try to evict only the affected entries.
 *     We evict "budgets" too because budget alerts depend on transaction totals.
 *
 * OWNERSHIP CHECK (getOwned private method):
 *   Without this, User A could delete User B's transaction by guessing the ID.
 *   We filter by BOTH transaction ID AND the authenticated user's ID.
 *   If they don't match, we return 404 (not 403).
 *
 *   WHY 404 NOT 403?
 *     403 Forbidden confirms: "this resource EXISTS but you can't access it."
 *     That leaks the existence of other users' data — an information disclosure.
 *     404 Not Found reveals nothing: "no transaction found for you with this ID."
 *
 * CSV EXPORT:
 *   Returns a byte[] with UTF-8 encoded CSV content.
 *   The controller sets Content-Disposition: attachment and Content-Type: text/csv
 *   so the browser downloads it as a file rather than displaying it.
 */
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository        userRepository;

    @Transactional
    @CacheEvict(value = {"transactions","monthlySummary","budgets"}, allEntries = true)
    public TransactionResponse create(Long userId, TransactionRequest req) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Transaction tx = Transaction.builder()
            .user(user)
            .amount(req.amount())
            .type(req.type())
            .category(req.category().toLowerCase().trim())  // normalise: "FOOD " → "food"
            .description(req.description())
            .date(req.date())
            .build();

        // save() on a new entity (id=null) → INSERT; returns entity with generated id populated
        return TransactionResponse.from(transactionRepository.save(tx));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "transactions",
        key = "#userId+'-'+#type+'-'+#category+'-'+#from+'-'+#to+'-'+#pageable.pageNumber+'-'+#pageable.pageSize")
    public Page<TransactionResponse> findAll(Long userId, TransactionType type,
            String category, LocalDate from, LocalDate to, Pageable pageable) {
        // .map() transforms Page<Transaction> → Page<TransactionResponse>
        // Spring Data applies the mapper to each element in the page
        return transactionRepository
            .findFiltered(userId, type, category, from, to, pageable)
            .map(TransactionResponse::from);  // method reference to static factory
    }

    @Transactional(readOnly = true)
    public TransactionResponse findById(Long userId, Long id) {
        return TransactionResponse.from(getOwned(userId, id));
    }

    @Transactional
    @CacheEvict(value = {"transactions","monthlySummary","budgets"}, allEntries = true)
    public TransactionResponse update(Long userId, Long id, TransactionRequest req) {
        Transaction tx = getOwned(userId, id);

        // Mutate the existing entity — Hibernate "dirty checking" detects changes
        // and generates an UPDATE statement automatically on transaction commit
        tx.setAmount(req.amount());
        tx.setType(req.type());
        tx.setCategory(req.category().toLowerCase().trim());
        tx.setDescription(req.description());
        tx.setDate(req.date());

        // save() on an existing entity (id set) → UPDATE (not INSERT)
        return TransactionResponse.from(transactionRepository.save(tx));
    }

    @Transactional
    @CacheEvict(value = {"transactions","monthlySummary","budgets"}, allEntries = true)
    public void delete(Long userId, Long id) {
        transactionRepository.delete(getOwned(userId, id));
    }

    /** Generates a CSV byte array for the given month. Used by the export endpoint. */
    @Transactional(readOnly = true)
    public byte[] exportCsv(Long userId, int month, int year) {
        StringBuilder sb = new StringBuilder("Date,Type,Category,Amount,Description\n");
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end   = start.withDayOfMonth(start.lengthOfMonth());

        // Pageable.unpaged() → no LIMIT/OFFSET → returns all matching rows
        transactionRepository.findFiltered(userId, null, null, start, end, Pageable.unpaged())
            .forEach(t -> sb.append(String.format("%s,%s,%s,%s,%s\n",
                t.getDate(), t.getType(), t.getCategory(), t.getAmount(),
                t.getDescription() == null ? "" : t.getDescription())));

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Shared ownership-verification helper used by findById, update, and delete.
     * findById(txId) loads the transaction regardless of owner.
     * .filter() passes only if the owner matches the requesting user.
     * orElseThrow() fires if the transaction doesn't exist OR belongs to another user.
     * Both cases return 404 — see class-level comment for why.
     */
    private Transaction getOwned(Long userId, Long txId) {
        return transactionRepository.findById(txId)
            .filter(t -> t.getUser().getId().equals(userId))
            .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + txId));
    }
}
