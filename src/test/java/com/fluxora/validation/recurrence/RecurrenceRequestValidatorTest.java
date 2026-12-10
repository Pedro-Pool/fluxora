package com.fluxora.validation.recurrence;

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

class RecurrenceRequestValidatorTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private RecurrenceRequest createRequest(
            RecurrenceFrequency frequency,
            RecurrenceEndType endType,
            LocalDate endDate,
            Integer maxOccurrences,
            Set<RecurrenceWeekDay> weekDays) {

        return new RecurrenceRequest(
                frequency,
                1,
                LocalDate.now(),
                LocalTime.of(9, 0),
                "America/Sao_Paulo",
                endType,
                endDate,
                maxOccurrences,
                weekDays
        );
    }

    @Test
    @DisplayName("Should accept daily recurrence without weekdays")
    void test_01() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept weekly recurrence with weekdays")
    void test_02() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.WEEKLY,
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY, RecurrenceWeekDay.FRIDAY)
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept monthly recurrence")
    void test_03() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.MONTHLY,
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept recurrence ending after occurrences")
    void test_04() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                10,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept recurrence ending on a specific date")
    void test_05() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.MONTHLY,
                RecurrenceEndType.ON_DATE,
                LocalDate.now().plusMonths(3),
                null,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject NEVER with end date")
    void test_06() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.NEVER,
                LocalDate.now().plusDays(10),
                null,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject NEVER with maximum occurrences")
    void test_07() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.NEVER,
                null,
                10,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES without maximum occurrences")
    void test_08() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                null,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with end date")
    void test_09() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.AFTER_OCCURRENCES,
                LocalDate.now().plusDays(10),
                10,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE without end date")
    void test_10() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.ON_DATE,
                null,
                null,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE with maximum occurrences")
    void test_11() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.ON_DATE,
                LocalDate.now().plusDays(10),
                10,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject weekly recurrence without weekdays")
    void test_12() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.WEEKLY,
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject weekly recurrence with empty weekdays")
    void test_13() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.WEEKLY,
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject daily recurrence with weekdays")
    void test_14() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.DAILY,
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject monthly recurrence with weekdays")
    void test_15() {
        RecurrenceRequest request = createRequest(
                RecurrenceFrequency.MONTHLY,
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.FRIDAY)
        );

        assertFalse(validator.validate(request).isEmpty());
    }
}