package com.fluxora.dto;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.dto.request.TaskRequest;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class TaskRequestTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private RecurrenceRequest createValidRecurrence() {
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

    private TaskRequest createValidRequest() {
        return new TaskRequest(
                "Test task",
                "Task description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                LocalTime.of(10, 0),
                1L,
                null,
                null
        );
    }

    @Test
    @DisplayName("Should accept task without recurrence")
    void test_01() {
        TaskRequest request = createValidRequest();

        assertNull(request.recurrence());
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept task with valid recurrence")
    void test_02() {
        TaskRequest request = new TaskRequest(
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                LocalTime.of(9, 0),
                1L,
                createValidRecurrence(),
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurrence with zero interval")
    void test_03() {
        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                0,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        TaskRequest request = new TaskRequest(
                "Recurring task", null, null, null,
                LocalDate.now(), null, null, recurrence,null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurrence with past start date")
    void test_04() {
        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now().minusDays(1),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        TaskRequest request = new TaskRequest(
                "Recurring task", null, null, null,
                LocalDate.now(), null, null, recurrence,null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurrence with invalid timezone")
    void test_05() {
        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "Invalid/Timezone",
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );

        TaskRequest request = new TaskRequest(
                "Recurring task", null, null, null,
                LocalDate.now(), null, null, recurrence,null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should preserve due time")
    void test_06() {
        LocalTime dueTime = LocalTime.of(14, 30);

        TaskRequest request = new TaskRequest(
                "Test task", null, null, null,
                LocalDate.now(), dueTime, null, null,null
        );

        assertEquals(dueTime, request.dueTime());
    }

    @Test
    @DisplayName("Should accept null due time")
    void test_07() {
        TaskRequest request = new TaskRequest(
                "Test task", null, null, null,
                LocalDate.now(), null, null, null,null
        );

        assertNull(request.dueTime());
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should preserve two argument constructor")
    void test_08() {
        TaskRequest request = new TaskRequest(
                "Test task",
                "Description"
        );

        assertEquals("Test task", request.title());
        assertEquals("Description", request.description());
        assertNull(request.recurrence());
        assertNull(request.dueTime());
    }
}
