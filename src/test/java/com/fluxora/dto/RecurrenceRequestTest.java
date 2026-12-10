package com.fluxora.dto;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.RecurrenceWeekDay;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceRequestTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private RecurrenceRequest createValidRequest() {
        return new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                LocalTime.of(9, 0),
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );
    }

    @Test
    @DisplayName("Should accept valid recurrence request")
    void test_01() {
        assertTrue(validator.validate(createValidRequest()).isEmpty());
    }

    @Test
    @DisplayName("Should reject null frequency")
    void test_02() {
        RecurrenceRequest request = new RecurrenceRequest(
                null, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null interval")
    void test_03() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, null, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject zero interval")
    void test_04() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 0, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject negative interval")
    void test_05() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, -1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null start date")
    void test_06() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, null, null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null timezone")
    void test_07() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                null, RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject blank timezone")
    void test_08() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "   ", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject empty timezone")
    void test_09() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null end type")
    void test_10() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", null,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject zero maximum occurrences")
    void test_11() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.AFTER_OCCURRENCES,
                null, 0, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject negative maximum occurrences")
    void test_12() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.AFTER_OCCURRENCES,
                null, -1, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept null maximum occurrences")
    void test_13() {
        assertTrue(validator.validate(createValidRequest()).isEmpty());
    }

    @Test
    @DisplayName("Should accept optional null start time")
    void test_14() {
        assertTrue(validator.validate(createValidRequest()).isEmpty());
    }

    @Test
    @DisplayName("Should reject start date in the past")
    void test_15() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now().minusDays(1), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept future start date")
    void test_16() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now().plusDays(1), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject invalid timezone")
    void test_17() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "Invalid/Timezone", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject NEVER with end date")
    void test_18() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                LocalDate.now().plusDays(10), null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject NEVER with maximum occurrences")
    void test_19() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, 10, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES without maximum occurrences")
    void test_20() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.AFTER_OCCURRENCES,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with end date")
    void test_21() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.AFTER_OCCURRENCES,
                LocalDate.now().plusDays(10), 10, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE without end date")
    void test_22() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.ON_DATE,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE with maximum occurrences")
    void test_23() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.ON_DATE,
                LocalDate.now().plusDays(10), 10, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject WEEKLY without weekdays")
    void test_24() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.WEEKLY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject DAILY with weekdays")
    void test_25() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.DAILY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, Set.of(RecurrenceWeekDay.MONDAY)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject MONTHLY with weekdays")
    void test_26() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.MONTHLY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, Set.of(RecurrenceWeekDay.MONDAY)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept WEEKLY with weekdays")
    void test_27() {
        RecurrenceRequest request = new RecurrenceRequest(
                RecurrenceFrequency.WEEKLY, 1, LocalDate.now(), null,
                "America/Sao_Paulo", RecurrenceEndType.NEVER,
                null, null, Set.of(
                RecurrenceWeekDay.MONDAY,
                RecurrenceWeekDay.WEDNESDAY
        )
        );

        assertTrue(validator.validate(request).isEmpty());
    }
}