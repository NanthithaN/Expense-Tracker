package com.expensetracker.unit;

import com.expensetracker.dto.ExpenseDtos.ExpenseRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MonetaryPrecisionTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void exactBigDecimalAddition() {
        assertEquals(
                new BigDecimal("300.30"),
                new BigDecimal("100.10").add(new BigDecimal("200.20")).setScale(2, RoundingMode.UNNECESSARY)
        );
        assertEquals(
                new BigDecimal("0.03"),
                new BigDecimal("0.01").add(new BigDecimal("0.02")).setScale(2, RoundingMode.UNNECESSARY)
        );
    }

    @Test
    void maxValidAmountPassesValidation() {
        ExpenseRequest req = new ExpenseRequest("Large purchase", new BigDecimal("9999999999.99"), LocalDate.now(), null);
        Set<ConstraintViolation<ExpenseRequest>> violations = validator.validate(req);
        assertTrue(violations.isEmpty());
    }

    @Test
    void threeDecimalPlacesRejected() {
        ExpenseRequest req = new ExpenseRequest("Invalid scale", new BigDecimal("100.123"), LocalDate.now(), null);
        assertFalse(validator.validate(req).isEmpty());
    }

    @Test
    void zeroNegativeAndNullAmountsRejected() {
        assertFalse(validator.validate(new ExpenseRequest("Zero", BigDecimal.ZERO, LocalDate.now(), null)).isEmpty());
        assertFalse(validator.validate(new ExpenseRequest("Negative", new BigDecimal("-10.00"), LocalDate.now(), null)).isEmpty());
        assertFalse(validator.validate(new ExpenseRequest("Null", null, LocalDate.now(), null)).isEmpty());
    }
}
