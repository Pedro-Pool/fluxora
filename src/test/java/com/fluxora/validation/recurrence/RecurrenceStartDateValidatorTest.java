package com.fluxora.validation.recurrence;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceStartDateValidatorTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private TestRequest createRequest(LocalDate startDate) {
        return new TestRequest(startDate);
    }

    private record TestRequest(
            @ValidRecurrenceStartDate LocalDate startDate
    ) {
    }

    @Test
    @DisplayName("Should reject yesterday as start date")
    void test_01() {
        TestRequest request = createRequest(LocalDate.now().minusDays(1));

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept today as start date")
    void test_02() {
        TestRequest request = createRequest(LocalDate.now());

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept tomorrow as start date")
    void test_03() {
        TestRequest request = createRequest(LocalDate.now().plusDays(1));

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept a distant future date")
    void test_04() {
        TestRequest request = createRequest(LocalDate.now().plusYears(5));

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept null start date")
    void test_05() {
        TestRequest request = createRequest(null);

        assertTrue(validator.validate(request).isEmpty());
    }
}