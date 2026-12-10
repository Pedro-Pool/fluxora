package com.fluxora.validation.recurrence;

import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.enums.*;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceUpdateRequestValidatorTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private RecurrenceUpdateRequest createRequest(
            RecurrenceUpdateScope scope,
            JsonNullable<String> title,
            JsonNullable<String> description,
            JsonNullable<TaskPriority> priority,
            JsonNullable<LocalDate> dueDate,
            JsonNullable<Long> assigneeId,
            JsonNullable<Set<Long>> categoryIds
    ) {
        return new RecurrenceUpdateRequest(
                scope,
                title,
                description,
                priority,
                dueDate,
                JsonNullable.undefined(),
                assigneeId,
                categoryIds,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );
    }

    @Test
    @DisplayName("Should accept partial update with THIS_OCCURRENCE scope")
    void test_01() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.of("Updated title"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept omitted fields in partial update")
    void test_02() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept null description")
    void test_03() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null title")
    void test_04() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject blank title")
    void test_05() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.of("   "),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject title longer than 150 characters")
    void test_06() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.of("a".repeat(151)),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null priority")
    void test_07() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null due date")
    void test_08() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null assignee")
    void test_09() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null category collection")
    void test_10() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept empty category collection")
    void test_11() {
        RecurrenceUpdateRequest request = createRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of())
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurrence configuration with THIS_OCCURRENCE scope")
    void test_12() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.WEEKLY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept frequency update with THIS_AND_FUTURE scope")
    void test_13() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.WEEKLY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(RecurrenceWeekDay.MONDAY))
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null frequency")
    void test_14() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject zero recurrence interval")
    void test_15() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(0),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject negative recurrence interval")
    void test_16() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(-1),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null recurrence interval")
    void test_17() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept valid future start date")
    void test_18() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(LocalDate.now().plusDays(1)),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject past start date")
    void test_19() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(LocalDate.now().minusDays(1)),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null start date")
    void test_20() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept valid IANA timezone")
    void test_21() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of("America/Sao_Paulo"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject invalid timezone")
    void test_22() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of("Invalid/Timezone"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null timezone")
    void test_23() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept weekly recurrence with weekdays")
    void test_24() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.WEEKLY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY
                ))
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject weekly recurrence without weekdays")
    void test_25() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.WEEKLY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of())
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject weekdays for daily recurrence")
    void test_26() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.DAILY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(RecurrenceWeekDay.MONDAY))
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject weekdays for monthly recurrence")
    void test_27() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceFrequency.MONTHLY),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(RecurrenceWeekDay.FRIDAY))
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept NEVER end type")
    void test_28() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.NEVER),
                JsonNullable.of(null),
                JsonNullable.of(null),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept AFTER_OCCURRENCES with positive maximum")
    void test_29() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.AFTER_OCCURRENCES),
                JsonNullable.undefined(),
                JsonNullable.of(10),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with null maximum")
    void test_30() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.AFTER_OCCURRENCES),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with end date")
    void test_31() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.AFTER_OCCURRENCES),
                JsonNullable.of(LocalDate.now().plusDays(10)),
                JsonNullable.of(10),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept ON_DATE with end date")
    void test_32() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.ON_DATE),
                JsonNullable.of(LocalDate.now().plusDays(10)),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE without end date")
    void test_33() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.ON_DATE),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject ON_DATE with maximum occurrences")
    void test_34() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.ON_DATE),
                JsonNullable.of(LocalDate.now().plusDays(10)),
                JsonNullable.of(10),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject end date before start date")
    void test_35() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(LocalDate.now().plusDays(10)),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.ON_DATE),
                JsonNullable.of(LocalDate.now().plusDays(5)),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null end type")
    void test_36() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject zero maximum occurrences")
    void test_37() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.AFTER_OCCURRENCES),
                JsonNullable.undefined(),
                JsonNullable.of(0),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject negative maximum occurrences")
    void test_38() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(RecurrenceEndType.AFTER_OCCURRENCES),
                JsonNullable.undefined(),
                JsonNullable.of(-1),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject null weekdays collection")
    void test_39() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject blank timezone")
    void test_40() {
        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(" "),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        assertFalse(validator.validate(request).isEmpty());
    }

}