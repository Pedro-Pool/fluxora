package com.fluxora.dto;

import com.fluxora.dto.request.RecurrenceCancellationRequest;
import com.fluxora.enums.RecurrenceCancellationScope;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceCancellationRequestTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    @Test
    @DisplayName("Should accept THIS_OCCURRENCE scope")
    void test_01() {
        RecurrenceCancellationRequest request =
                new RecurrenceCancellationRequest(
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept THIS_AND_FUTURE scope")
    void test_02() {
        RecurrenceCancellationRequest request =
                new RecurrenceCancellationRequest(
                        RecurrenceCancellationScope.THIS_AND_FUTURE
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept ENTIRE_SERIES scope")
    void test_03() {
        RecurrenceCancellationRequest request =
                new RecurrenceCancellationRequest(
                        RecurrenceCancellationScope.ENTIRE_SERIES
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null cancellation scope")
    void test_04() {
        RecurrenceCancellationRequest request =
                new RecurrenceCancellationRequest(null);

        assertFalse(validator.validate(request).isEmpty());
    }
}
