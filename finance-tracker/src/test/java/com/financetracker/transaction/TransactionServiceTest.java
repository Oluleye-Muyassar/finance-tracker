package com.financetracker.transaction;

import com.financetracker.exception.ResourceNotFoundException;
import com.financetracker.transaction.dto.TransactionRequest;
import com.financetracker.transaction.entity.*;
import com.financetracker.transaction.repository.TransactionRepository;
import com.financetracker.transaction.service.TransactionService;
import com.financetracker.user.entity.User;
import com.financetracker.user.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * TUTORIAL: Testing Service Logic and Security Patterns
 * -------------------------------------------------------
 * TransactionService has three types of logic worth testing:
 *   1. Happy path  — normal operations complete correctly
 *   2. Edge cases  — category normalisation ("FOOD " → "food")
 *   3. Security    — ownership check prevents cross-user access
 *
 * @BeforeEach:
 *   Runs BEFORE EACH test method to reset shared state.
 *   We rebuild `user` so tests don't accidentally share a mutated object.
 *   Each test should be independent — one test's side effects must not
 *   affect another. @BeforeEach enforces this for shared fixtures.
 *
 * PageImpl in findAll test:
 *   PageImpl is Spring's concrete implementation of Page<T>.
 *   In tests, we can't call the real DB query, so we return a controlled
 *   PageImpl wrapping an empty list. This verifies the method delegates
 *   correctly without checking the SQL.
 *
 * THE OWNERSHIP SECURITY TEST (delete_throws_onWrongOwner):
 *   This test verifies the most critical security property of the service:
 *   User A cannot delete User B's transaction.
 *   We create a transaction owned by userId=99, then try to delete it as userId=1.
 *   Expected: ResourceNotFoundException.
 *   Also verify: transactionRepository.delete() was NEVER called.
 *   The "never" verify is as important as the exception — confirms the
 *   security check runs BEFORE the mutation.
 */
@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock UserRepository        userRepository;
    @InjectMocks TransactionService transactionService;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).email("test@test.com").name("Test").build();
    }

    @Test
    void create_persistsTransaction_andReturnsResponse() {
        var request = new TransactionRequest(
            new BigDecimal("150.00"), TransactionType.EXPENSE, "Food", "Lunch", LocalDate.now());
        var saved = Transaction.builder()
            .id(10L).user(user).amount(request.amount())
            .type(request.type()).category("food").date(request.date()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(transactionRepository.save(any())).thenReturn(saved);

        var response = transactionService.create(1L, request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.amount()).isEqualByComparingTo("150.00");
        assertThat(response.category()).isEqualTo("food");
        assertThat(response.type()).isEqualTo(TransactionType.EXPENSE);
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    void create_normalisesCategory_toLowercaseAndTrimmed() {
        // "  SALARY  " should become "salary" — tests the normalisation logic
        var request = new TransactionRequest(
            new BigDecimal("5000"), TransactionType.INCOME, "  SALARY  ", null, LocalDate.now());
        var saved = Transaction.builder().id(1L).user(user)
            .amount(request.amount()).type(request.type()).category("salary")
            .date(request.date()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(transactionRepository.save(any())).thenReturn(saved);

        var response = transactionService.create(1L, request);

        assertThat(response.category()).isEqualTo("salary");
    }

    @Test
    void create_throws_whenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.create(99L,
            new TransactionRequest(BigDecimal.TEN, TransactionType.EXPENSE, "food", null, LocalDate.now())))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("User not found");
    }

    @Test
    void findAll_delegatesToRepository_withCorrectUserId() {
        var pageable = PageRequest.of(0, 10);
        when(transactionRepository.findFiltered(any(), any(), any(), any(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));

        var result = transactionService.findAll(1L, null, null, null, null, pageable);

        assertThat(result).isEmpty();
        // Critical: verify the correct userId was passed — not someone else's
        verify(transactionRepository).findFiltered(1L, null, null, null, null, pageable);
    }

    @Test
    void delete_succeeds_whenOwnerMatches() {
        var tx = Transaction.builder().id(5L).user(user).build();
        when(transactionRepository.findById(5L)).thenReturn(Optional.of(tx));

        transactionService.delete(1L, 5L);

        verify(transactionRepository).delete(tx);
    }

    @Test
    void delete_throws_whenTransactionBelongsToAnotherUser() {
        // Transaction belongs to userId=99, but request comes from userId=1
        var otherUser = User.builder().id(99L).build();
        var tx = Transaction.builder().id(5L).user(otherUser).build();
        when(transactionRepository.findById(5L)).thenReturn(Optional.of(tx));

        assertThatThrownBy(() -> transactionService.delete(1L, 5L))
            .isInstanceOf(ResourceNotFoundException.class);

        // Security assertion: confirm delete() was never called despite the entity existing
        verify(transactionRepository, never()).delete(any());
    }

    @Test
    void update_mutatesFields_andSavesEntity() {
        var existing = Transaction.builder()
            .id(3L).user(user).amount(new BigDecimal("100"))
            .type(TransactionType.EXPENSE).category("food").date(LocalDate.now()).build();

        var request = new TransactionRequest(
            new BigDecimal("200"), TransactionType.EXPENSE, "Groceries", "Weekly shop", LocalDate.now());

        when(transactionRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(transactionRepository.save(any())).thenReturn(existing);

        transactionService.update(1L, 3L, request);

        // Verify the entity was mutated correctly before save
        assertThat(existing.getAmount()).isEqualByComparingTo("200");
        assertThat(existing.getCategory()).isEqualTo("groceries");   // normalised
        verify(transactionRepository).save(existing);
    }
}
