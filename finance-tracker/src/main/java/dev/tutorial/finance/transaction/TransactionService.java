package dev.tutorial.finance.transaction;

import dev.tutorial.finance.category.CategoryRepository;
import dev.tutorial.finance.messaging.TransactionEventOutbox;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransactionService {

    private static final Set<String> SORTABLE = Set.of("occurredOn", "createdAt", "amount", "currency", "description");

    private final TransactionRepository repository;
    private final CategoryRepository categories;
    private final TransactionEventOutbox events;

    TransactionService(TransactionRepository repository, CategoryRepository categories,
                       TransactionEventOutbox events) {

        this.repository = repository;
        this.categories = categories;
        this.events = events;
    }

    @Transactional
    @CacheEvict(value = "currencyTotals", key = "#ownerId")
    public TransactionResponse create(String ownerId, CreateTransactionRequest request) {

        var transaction = new Transaction(ownerId, request.amount(), request.currency(),
            request.description(), request.occurredOn());

        if (request.categoryId() != null) {

            var category = categories.findByIdAndOwnerId(request.categoryId(), ownerId)

                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
            transaction.assignCategory(category);
        }

        var saved = repository.save(transaction);

        events.recordCreated(saved);

        return TransactionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> list(String ownerId, Pageable pageable) {

        return repository.findByOwnerId(ownerId, pageable).map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public TransactionDetailResponse get(String ownerId, UUID id) {

        return repository.findDetail(id, ownerId)
            .map(TransactionDetailResponse::from)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> search(String ownerId, LocalDate from, LocalDate to,
                                            UUID categoryId, Pageable pageable) {

        Specification<Transaction> spec = (root, query, cb) -> cb.equal(root.get("ownerId"), ownerId);

        if (from != null) {
            spec = spec.and((root, query, cb) ->
                cb.greaterThanOrEqualTo(root.get("occurredOn"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) ->
                cb.lessThanOrEqualTo(root.get("occurredOn"), to));
        }
        if (categoryId != null) {

            spec = spec.and((root, query, cb) ->
                cb.equal(root.get("category").get("id"), categoryId));
        }

        return repository.findAll(spec, stable(pageable)).map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "currencyTotals", key = "#ownerId")
    public List<CurrencySummary> totals(String ownerId) {

        return repository.totals(ownerId).stream()
            .map(row -> new CurrencySummary(row.getCurrency(), row.getTotal()))
            .toList();
    }

    private static Pageable stable(Pageable pageable) {
        if (pageable.isUnpaged()) {
            return pageable;
        }
        for (var order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field");
            }
        }
        var sort = pageable.getSort().isSorted() ? pageable.getSort() : Sort.by(Sort.Order.desc("occurredOn"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort.and(Sort.by(Sort.Order.desc("id"))));
    }

    public record CurrencySummary(String currency, java.math.BigDecimal total)
            implements java.io.Serializable { }
}
