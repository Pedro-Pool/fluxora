package com.fluxora.validation.recurrence;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.dto.request.TaskRequest;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.TaskStatus;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class TaskRecurrenceValidatorTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private RecurrenceRequest createValidRecurrence(LocalDate startDate) {
        return new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                LocalTime.of(9, 0),
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                null
        );
    }

    private TaskRequest createRequest(
            LocalDate dueDate,
            RecurrenceRequest recurrence,
            TaskStatus status) {

        return new TaskRequest(
                "Test task",
                "Description",
                status,
                null,
                dueDate,
                null,
                null,
                recurrence,
                null
        );
    }

    @Test
    @DisplayName("Should accept task without recurrence and due date")
    void test_01() {
        TaskRequest request = createRequest(null, null, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurring task without due date")
    void test_02() {
        TaskRequest request = createRequest(
                null,
                createValidRecurrence(LocalDate.now()),
                null
        );

        assertTrue(validator.validate(request).stream()
                .anyMatch(violation ->
                        violation.getPropertyPath().toString().equals("dueDate")));
    }

    @Test
    @DisplayName("Should accept matching due date and start date")
    void test_03() {
        LocalDate date = LocalDate.now();

        TaskRequest request = createRequest(
                date,
                createValidRecurrence(date),
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject different due date and start date")
    void test_04() {
        TaskRequest request = createRequest(
                LocalDate.now().plusDays(1),
                createValidRecurrence(LocalDate.now()),
                null
        );

        assertTrue(validator.validate(request).stream()
                .anyMatch(violation ->
                        violation.getPropertyPath().toString().equals("dueDate")));
    }

    @Test
    @DisplayName("Should accept recurring task with valid future dates")
    void test_05() {
        LocalDate date = LocalDate.now().plusDays(10);

        TaskRequest request = createRequest(
                date,
                createValidRecurrence(date),
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept task with due date and without recurrence")
    void test_06() {
        TaskRequest request = createRequest(
                LocalDate.now(),
                null,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject recurring task with DONE status")
    void test_07() {
        LocalDate date = LocalDate.now();

        TaskRequest request = createRequest(
                date,
                createValidRecurrence(date),
                TaskStatus.DONE
        );

        assertTrue(validator.validate(request).stream()
                .anyMatch(violation ->
                        violation.getPropertyPath().toString().equals("status")));
    }

    @Test
    @DisplayName("Should reject recurring task with CANCELED status")
    void test_08() {
        LocalDate date = LocalDate.now();

        TaskRequest request = createRequest(
                date,
                createValidRecurrence(date),
                TaskStatus.CANCELED
        );

        assertTrue(validator.validate(request).stream()
                .anyMatch(violation ->
                        violation.getPropertyPath().toString().equals("status")));
    }
}
