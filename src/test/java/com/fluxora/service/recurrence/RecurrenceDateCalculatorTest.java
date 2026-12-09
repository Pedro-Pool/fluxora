package com.fluxora.service.recurrence;

import com.fluxora.entity.Project;
import com.fluxora.entity.RecurrenceSeries;
import com.fluxora.entity.User;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.RecurrenceWeekDay;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceDateCalculatorTest {

    private RecurrenceDateCalculator calculator;
    private Project project;
    private User user;

    @BeforeEach
    void setUp() {
        calculator = new RecurrenceDateCalculator();

        project = new Project("Project test", "Description");
        user = new User("User test", "test@email.com", "password");
    }

    private RecurrenceSeries createDailySeries(int intervalValue) {
        return new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.DAILY,
                intervalValue,
                LocalDate.now().plusDays(1),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );
    }

    @Test
    @DisplayName("Should calculate next date for daily recurrence with one-day interval")
    void test_01() {
        RecurrenceSeries series = createDailySeries(1);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        LocalDate result = calculator.calculateNextDate(series, currentDate);

        assertEquals(LocalDate.of(2026, 12, 11), result);
    }

    @Test
    @DisplayName("Should calculate next date for daily recurrence with two-day interval")
    void test_02() {
        RecurrenceSeries series = createDailySeries(2);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        LocalDate result = calculator.calculateNextDate(series, currentDate);

        assertEquals(LocalDate.of(2026, 12, 12), result);
    }

    @Test
    @DisplayName("Should calculate next date for daily recurrence with seven-day interval")
    void test_03() {
        RecurrenceSeries series = createDailySeries(7);
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        LocalDate result = calculator.calculateNextDate(series, currentDate);

        assertEquals(LocalDate.of(2026, 12, 17), result);
    }

    @Test
    @DisplayName("Should preserve original recurrence calendar when task is completed late")
    void test_04() {
        RecurrenceSeries series = createDailySeries(3);
        LocalDate scheduledDate = LocalDate.of(2026, 12, 10);
        LocalDate completionDate = LocalDate.of(2026, 12, 12);

        LocalDate result = calculator.calculateNextDate(series, scheduledDate);

        assertEquals(LocalDate.of(2026, 12, 13), result);
        assertNotEquals(
                completionDate.plusDays(3),
                result
        );
    }

    @Test
    @DisplayName("Should reject null recurrence series")
    void test_05() {
        LocalDate currentDate = LocalDate.of(2026, 12, 10);

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateNextDate(null, currentDate)
        );
    }

    @Test
    @DisplayName("Should reject null current date")
    void test_06() {
        RecurrenceSeries series = createDailySeries(1);

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateNextDate(series, null)
        );
    }

    @Test
    @DisplayName("Should calculate next occurrence in the same weekly cycle")
    void test_07() {
        LocalDate startDate = LocalDate.now();

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.WEDNESDAY)
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                startDate
        );

        assertEquals(startDate.with(
                java.time.temporal.TemporalAdjusters.next(
                        java.time.DayOfWeek.WEDNESDAY
                )
        ), result);
    }

    @Test
    @DisplayName("Should calculate next occurrence in another week")
    void test_08() {
        LocalDate startDate = LocalDate.now().with(
                java.time.temporal.TemporalAdjusters.next(
                        java.time.DayOfWeek.MONDAY
                )
        );

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                startDate
        );

        assertEquals(startDate.plusWeeks(1), result);
    }

    @Test
    @DisplayName("Should respect a two-week recurrence interval")
    void test_09() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                2,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY,
                        RecurrenceWeekDay.FRIDAY
                )
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 11)
        );

        assertEquals(LocalDate.of(2026, 12, 21), result);
    }

    @Test
    @DisplayName("Should calculate next occurrence with multiple selected weekdays")
    void test_10() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY,
                        RecurrenceWeekDay.FRIDAY
                )
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 9)
        );

        assertEquals(LocalDate.of(2026, 12, 11), result);
    }

    @Test
    @DisplayName("Should calculate next occurrence when start date is in the middle of the week")
    void test_11() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.FRIDAY
                )
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 9)
        );

        assertEquals(LocalDate.of(2026, 12, 11), result);
    }

    @Test
    @DisplayName("Should not generate occurrences before the recurrence start date")
    void test_12() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 6)
        );

        assertEquals(LocalDate.of(2026, 12, 14), result);
    }

    @Test
    @DisplayName("Should skip weekly occurrence dates that have already passed")
    void test_13() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY,
                        RecurrenceWeekDay.FRIDAY
                )
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 16)
        );

        assertEquals(LocalDate.of(2026, 12, 18), result);
    }

    @Test
    @DisplayName("Should respect a three-week recurrence interval")
    void test_14() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.WEEKLY,
                3,
                LocalDate.of(2026, 12, 9),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY,
                        RecurrenceWeekDay.FRIDAY
                )
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2026, 12, 11)
        );

        assertEquals(LocalDate.of(2026, 12, 28), result);
    }

    @Test
    @DisplayName("Should calculate next occurrence in the following month")
    void test_15() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2027, 1, 15),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 1, 15)
        );

        assertEquals(LocalDate.of(2027, 2, 15), result);
    }

    @Test
    @DisplayName("Should adjust occurrence to February last day in a non-leap year")
    void test_16() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2027, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 1, 31)
        );

        assertEquals(LocalDate.of(2027, 2, 28), result);
    }

    @Test
    @DisplayName("Should adjust occurrence to February last day in a leap year")
    void test_17() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2028, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2028, 1, 31)
        );

        assertEquals(LocalDate.of(2028, 2, 29), result);
    }

    @Test
    @DisplayName("Should preserve original day 31 after February adjustment")
    void test_18() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2027, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 2, 28)
        );

        assertEquals(LocalDate.of(2027, 3, 31), result);
    }

    @Test
    @DisplayName("Should preserve original day 30 after February adjustment")
    void test_19() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2027, 1, 30),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 2, 28)
        );

        assertEquals(LocalDate.of(2027, 3, 30), result);
    }

    @Test
    @DisplayName("Should respect a two-month recurrence interval")
    void test_20() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                2,
                LocalDate.of(2027, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 1, 31)
        );

        assertEquals(LocalDate.of(2027, 3, 31), result);
    }

    @Test
    @DisplayName("Should respect a three-month recurrence interval")
    void test_21() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                3,
                LocalDate.of(2027, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 1, 31)
        );

        assertEquals(LocalDate.of(2027, 4, 30), result);
    }

    @Test
    @DisplayName("Should preserve original day after multiple monthly adjustments")
    void test_22() {
        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.of(2027, 1, 31),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate result = calculator.calculateNextDate(
                series,
                LocalDate.of(2027, 4, 30)
        );

        assertEquals(LocalDate.of(2027, 5, 31), result);
    }
}
