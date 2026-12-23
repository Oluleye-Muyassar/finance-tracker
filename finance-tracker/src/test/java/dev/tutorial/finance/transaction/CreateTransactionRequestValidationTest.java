package dev.tutorial.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CreateTransactionRequestValidationTest {
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final LocalDate DAY = LocalDate.of(2026, 11, 16);

    @Test void acceptsAWellFormedRequest() {
        var request = new CreateTransactionRequest(new BigDecimal("125.00"), "NGN", "Lunch", DAY, null);
        assertThat(VALIDATOR.validate(request)).isEmpty();
    }

    @Test void rejectsZeroAmountAndLowercaseCurrency() {
        var request = new CreateTransactionRequest(BigDecimal.ZERO, "ngn", "Bad", DAY, null);
        assertThat(VALIDATOR.validate(request)).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test void rejectsMissingDateAndOverlongDescription() {
        var request = new CreateTransactionRequest(new BigDecimal("1.00"), "USD", "x".repeat(241), null, null);
        assertThat(VALIDATOR.validate(request)).hasSize(2);
    }
}
