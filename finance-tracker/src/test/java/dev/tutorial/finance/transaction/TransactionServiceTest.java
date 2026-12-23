package dev.tutorial.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import dev.tutorial.finance.category.CategoryRepository;
import dev.tutorial.finance.messaging.TransactionEventOutbox;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {
    @Mock TransactionRepository repository;
    @Mock CategoryRepository categories;
    @Mock TransactionEventOutbox events;
    @InjectMocks TransactionService service;

    @Test
    void listAlwaysScopesRepositoryQueryToAuthenticatedOwner() {
        var page = PageRequest.of(0, 20);
        var transaction = new Transaction("alice", new BigDecimal("12.50"), "NGN", "Lunch", LocalDate.of(2026, 9, 22));
        when(repository.findByOwnerId(eq("alice"), eq(page)))
            .thenReturn(new PageImpl<>(List.of(transaction)));

        var result = service.list("alice", page);

        verify(repository).findByOwnerId("alice", page);
        assertThat(result.getContent()).singleElement().satisfies(item ->
            assertThat(item.amount()).isEqualByComparingTo("12.50"));
    }

    @Test
    void createStoresTransactionAndOutboxEventTogether() {
        when(repository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new CreateTransactionRequest(new BigDecimal("30.00"), "NGN",
            "Internet", LocalDate.of(2026, 9, 23), null);

        service.create("alice", request);

        var saved = org.mockito.ArgumentCaptor.forClass(Transaction.class);
        verify(repository).save(saved.capture());
        verify(events).recordCreated(saved.getValue());
    }

    @Test
    void searchUsesNewestFirstWithIdTiebreakWhenClientSendsNoSort() {
        when(repository.findAll(ArgumentMatchers.<Specification<Transaction>>any(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        service.search("alice", null, null, null, PageRequest.of(0, 20));

        var captured = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(ArgumentMatchers.<Specification<Transaction>>any(), captured.capture());
        assertThat(captured.getValue().getSort().toList())
            .extracting(Sort.Order::getProperty)
            .containsExactly("occurredOn", "id");
    }

    @Test
    void searchRejectsSortFieldsOutsideTheWhitelist() {
        var page = PageRequest.of(0, 20, Sort.by("ownerId"));
        assertThatThrownBy(() -> service.search("alice", null, null, null, page))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(400));
    }
}
