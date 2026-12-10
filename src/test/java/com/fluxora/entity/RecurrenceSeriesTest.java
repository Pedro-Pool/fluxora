package com.fluxora.entity;

import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.RecurrenceFrequency;
import com.fluxora.enums.RecurrenceSeriesStatus;
import com.fluxora.enums.RecurrenceWeekDay;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RecurrenceSeriesTest {

    private Project createProject() {
        return new Project("Test Project", null);
    }

    private User createUser() {
        return new User(
                "Test User",
                "test@example.com",
                "password"
        );
    }

    @Test
    @DisplayName("Should create a valid daily recurrence series")
    void test_01() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertNotNull(series);
        assertEquals(RecurrenceFrequency.DAILY, series.getFrequency());
        assertEquals(1, series.getIntervalValue());
        assertEquals(1, series.getOccurrencesCreated());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, series.getStatus());
        assertTrue(series.isActive());
        assertNull(series.getStartTime());
        assertTrue(series.getWeekDays().isEmpty());
    }

    @Test
    @DisplayName("Should create a valid weekly recurrence series")
    void test_02() {
        Set<RecurrenceWeekDay> weekDays = Set.of(
                RecurrenceWeekDay.MONDAY,
                RecurrenceWeekDay.WEDNESDAY,
                RecurrenceWeekDay.FRIDAY
        );

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                2,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                weekDays
        );

        assertNotNull(series);
        assertEquals(RecurrenceFrequency.WEEKLY, series.getFrequency());
        assertEquals(2, series.getIntervalValue());
        assertEquals(weekDays, series.getWeekDays());
        assertTrue(series.isActive());
    }

    @Test
    @DisplayName("Should create a valid monthly recurrence series")
    void test_03() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.MONTHLY,
                3,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertNotNull(series);
        assertEquals(RecurrenceFrequency.MONTHLY, series.getFrequency());
        assertEquals(3, series.getIntervalValue());
        assertTrue(series.getWeekDays().isEmpty());
    }

    @Test
    @DisplayName("Should create a recurrence series without a scheduled time")
    void test_04() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertNull(series.getStartTime());
    }

    @Test
    @DisplayName("Should create a recurrence series with a scheduled time")
    void test_05() {
        LocalTime startTime = LocalTime.of(9, 30);

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                startTime,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertNotNull(series.getStartTime());
        assertEquals(startTime, series.getStartTime());
    }
    @Test
    @DisplayName("Should reject a null project")
    void test_06() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        null,
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a null creator")
    void test_07() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        null,
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a null frequency")
    void test_08() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        null,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a null interval")
    void test_09() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        null,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a null start date")
    void test_10() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        null,
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a null or blank timezone")
    void test_11() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new RecurrenceSeries(
                                createProject(),
                                createUser(),
                                RecurrenceFrequency.DAILY,
                                1,
                                LocalDate.now(),
                                null,
                                null,
                                RecurrenceEndType.NEVER,
                                null,
                                null,
                                Set.of()
                        )
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new RecurrenceSeries(
                                createProject(),
                                createUser(),
                                RecurrenceFrequency.DAILY,
                                1,
                                LocalDate.now(),
                                null,
                                "",
                                RecurrenceEndType.NEVER,
                                null,
                                null,
                                Set.of()
                        )
                ),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        new RecurrenceSeries(
                                createProject(),
                                createUser(),
                                RecurrenceFrequency.DAILY,
                                1,
                                LocalDate.now(),
                                null,
                                "   ",
                                RecurrenceEndType.NEVER,
                                null,
                                null,
                                Set.of()
                        )
                )
        );
    }

    @Test
    @DisplayName("Should reject a null end type")
    void test_12() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        null,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a zero interval")
    void test_13() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        0,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a negative interval")
    void test_14() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        -1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a start date before today in the series timezone")
    void test_15() {
        LocalDate yesterday = LocalDate.now(
                ZoneId.of("America/Sao_Paulo")
        ).minusDays(1);

        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        yesterday,
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should accept a start date equal to today in the series timezone")
    void test_16() {
        LocalDate today = LocalDate.now(
                ZoneId.of("America/Sao_Paulo")
        );

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                today,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals(today, series.getStartDate());
    }

    @Test
    @DisplayName("Should accept a future start date")
    void test_17() {
        LocalDate futureDate = LocalDate.now(
                ZoneId.of("America/Sao_Paulo")
        ).plusDays(10);

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                futureDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals(futureDate, series.getStartDate());
    }

    @Test
    @DisplayName("Should accept a valid timezone")
    void test_18() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(ZoneId.of("America/Sao_Paulo")),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals("America/Sao_Paulo", series.getTimezone());
    }

    @Test
    @DisplayName("Should reject an invalid timezone")
    void test_19() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "Invalid/Timezone",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject a timezone longer than 64 characters")
    void test_20() {
        String timezone = "A".repeat(65);

        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        timezone,
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should accept NEVER without end date or maximum occurrences")
    void test_21() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals(RecurrenceEndType.NEVER, series.getEndType());
        assertNull(series.getEndDate());
        assertNull(series.getMaxOccurrences());
    }

    @Test
    @DisplayName("Should accept AFTER_OCCURRENCES with a positive maximum")
    void test_22() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                10,
                Set.of()
        );

        assertEquals(RecurrenceEndType.AFTER_OCCURRENCES, series.getEndType());
        assertEquals(10, series.getMaxOccurrences());
    }

    @Test
    @DisplayName("Should accept ON_DATE with end date equal to start date")
    void test_23() {
        LocalDate startDate = LocalDate.now();

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.ON_DATE,
                startDate,
                null,
                Set.of()
        );

        assertEquals(RecurrenceEndType.ON_DATE, series.getEndType());
        assertEquals(startDate, series.getEndDate());
    }

    @Test
    @DisplayName("Should reject NEVER with an end date")
    void test_24() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        LocalDate.now().plusDays(10),
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject NEVER with maximum occurrences")
    void test_25() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        10,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES without maximum occurrences")
    void test_26() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.AFTER_OCCURRENCES,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with zero maximum occurrences")
    void test_27() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.AFTER_OCCURRENCES,
                        null,
                        0,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject AFTER_OCCURRENCES with negative maximum occurrences")
    void test_28() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.AFTER_OCCURRENCES,
                        null,
                        -1,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject ON_DATE without an end date")
    void test_29() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.ON_DATE,
                        null,
                        null,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject ON_DATE with maximum occurrences")
    void test_30() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.ON_DATE,
                        LocalDate.now().plusDays(10),
                        10,
                        Set.of()
                )
        );
    }

    @Test
    @DisplayName("Should reject an end date before the start date")
    void test_31() {
        LocalDate startDate = LocalDate.now().plusDays(5);
        LocalDate endDate = startDate.minusDays(1);

        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        startDate,
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.ON_DATE,
                        endDate,
                        null,
                        Set.of()
                )
        );
    }
    @Test
    @DisplayName("Should accept weekly recurrence with one weekday")
    void test_32() {
        Set<RecurrenceWeekDay> weekDays = Set.of(
                RecurrenceWeekDay.MONDAY
        );

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                weekDays
        );

        assertEquals(weekDays, series.getWeekDays());
    }
    @Test
    @DisplayName("Should accept weekly recurrence with multiple weekdays")
    void test_33() {
        Set<RecurrenceWeekDay> weekDays = Set.of(
                RecurrenceWeekDay.MONDAY,
                RecurrenceWeekDay.WEDNESDAY,
                RecurrenceWeekDay.FRIDAY
        );

        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                weekDays
        );

        assertEquals(weekDays, series.getWeekDays());
        assertEquals(3, series.getWeekDays().size());
    }
    @Test
    @DisplayName("Should reject weekly recurrence without selected weekdays")
    void test_34() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.WEEKLY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );
    }
    @Test
    @DisplayName("Should reject selected weekdays in daily recurrence")
    void test_35() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.DAILY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of(RecurrenceWeekDay.MONDAY)
                )
        );
    }
    @Test
    @DisplayName("Should reject selected weekdays in monthly recurrence")
    void test_36() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecurrenceSeries(
                        createProject(),
                        createUser(),
                        RecurrenceFrequency.MONTHLY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of(RecurrenceWeekDay.FRIDAY)
                )
        );
    }
    @Test
    @DisplayName("Should initialize occurrences created with one")
    void test_37() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals(1, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should allow registering a new occurrence when series is active")
    void test_38() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertDoesNotThrow(series::registerOccurrence);
    }
    @Test
    @DisplayName("Should increment occurrences created correctly")
    void test_39() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.registerOccurrence();

        assertEquals(2, series.getOccurrencesCreated());

        series.registerOccurrence();

        assertEquals(3, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should prevent registering occurrences when maximum is reached")
    void test_40() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                2,
                Set.of()
        );

        series.registerOccurrence();

        assertEquals(2, series.getOccurrencesCreated());

        assertThrows(IllegalStateException.class, series::registerOccurrence);
    }
    @Test
    @DisplayName("Should prevent registering occurrences when series is not active")
    void test_41() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.cancel();

        assertThrows(IllegalStateException.class, series::registerOccurrence);
        assertEquals(1, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should prevent occurrence counter overflow")
    void test_42() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        ReflectionTestUtils.setField(
                series,
                "occurrencesCreated",
                Integer.MAX_VALUE
        );

        assertThrows(IllegalStateException.class, series::registerOccurrence);

        assertEquals(Integer.MAX_VALUE, series.getOccurrencesCreated());
    }

    @Test
    @DisplayName("Should allow canceling an active series")
    void test_43() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.cancel();

        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());
        assertFalse(series.isActive());
    }
    @Test
    @DisplayName("Should prevent canceling an already canceled or ended series")
    void test_44() {
        RecurrenceSeries canceledSeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        canceledSeries.cancel();

        assertThrows(IllegalStateException.class, canceledSeries::cancel);

        RecurrenceSeries endedSeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        endedSeries.end();

        assertThrows(IllegalStateException.class, endedSeries::cancel);
    }
    @Test
    @DisplayName("Should allow ending an active series")
    void test_45() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.end();

        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());
        assertFalse(series.isActive());
    }
    @Test
    @DisplayName("Should prevent ending an already canceled or ended series")
    void test_46() {
        RecurrenceSeries canceledSeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        canceledSeries.cancel();

        assertThrows(IllegalStateException.class, canceledSeries::end);

        RecurrenceSeries endedSeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        endedSeries.end();

        assertThrows(IllegalStateException.class, endedSeries::end);
    }
    @Test
    @DisplayName("Should correctly identify whether series is active")
    void test_47() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertTrue(series.isActive());

        series.cancel();

        assertFalse(series.isActive());

        RecurrenceSeries endedSeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        endedSeries.end();

        assertFalse(endedSeries.isActive());
    }
    @Test
    @DisplayName("Should add a weekday to a weekly series")
    void test_48() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        series.addWeekDay(RecurrenceWeekDay.WEDNESDAY);

        assertEquals(2, series.getWeekDays().size());
        assertTrue(series.getWeekDays().contains(RecurrenceWeekDay.MONDAY));
        assertTrue(series.getWeekDays().contains(RecurrenceWeekDay.WEDNESDAY));
    }
    @Test
    @DisplayName("Should remove a weekday when other weekdays remain")
    void test_49() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY
                )
        );

        series.removeWeekDay(RecurrenceWeekDay.MONDAY);

        assertEquals(1, series.getWeekDays().size());
        assertFalse(series.getWeekDays().contains(RecurrenceWeekDay.MONDAY));
        assertTrue(series.getWeekDays().contains(RecurrenceWeekDay.WEDNESDAY));
    }
    @Test
    @DisplayName("Should prevent removing the last selected weekday")
    void test_50() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        assertThrows(
                IllegalStateException.class,
                () -> series.removeWeekDay(RecurrenceWeekDay.MONDAY)
        );

        assertEquals(1, series.getWeekDays().size());
    }
    @Test
    @DisplayName("Should prevent adding weekdays to non-weekly series")
    void test_51() {
        RecurrenceSeries dailySeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertThrows(
                IllegalStateException.class,
                () -> dailySeries.addWeekDay(RecurrenceWeekDay.MONDAY)
        );

        RecurrenceSeries monthlySeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertThrows(
                IllegalStateException.class,
                () -> monthlySeries.addWeekDay(RecurrenceWeekDay.MONDAY)
        );
    }
    @Test
    @DisplayName("Should prevent removing weekdays from non-weekly series")
    void test_52() {
        RecurrenceSeries dailySeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertThrows(
                IllegalStateException.class,
                () -> dailySeries.removeWeekDay(RecurrenceWeekDay.MONDAY)
        );

        RecurrenceSeries monthlySeries = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.MONTHLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertThrows(
                IllegalStateException.class,
                () -> monthlySeries.removeWeekDay(RecurrenceWeekDay.MONDAY)
        );
    }
    @Test
    @DisplayName("Should reject a null weekday")
    void test_53() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> series.addWeekDay(null)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> series.removeWeekDay(null)
                )
        );
    }


    @Test
    @DisplayName("Should update recurrence series configuration")
    void test_54() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        LocalDate newStartDate = LocalDate.now().plusDays(5);
        Set<RecurrenceWeekDay> newWeekDays = Set.of(
                RecurrenceWeekDay.MONDAY,
                RecurrenceWeekDay.WEDNESDAY
        );

        series.updateConfiguration(
                RecurrenceFrequency.WEEKLY,
                2,
                newStartDate,
                LocalTime.of(9, 30),
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                10,
                newWeekDays
        );

        assertAll(
                () -> assertEquals(RecurrenceFrequency.WEEKLY, series.getFrequency()),
                () -> assertEquals(2, series.getIntervalValue()),
                () -> assertEquals(newStartDate, series.getStartDate()),
                () -> assertEquals(LocalTime.of(9, 30), series.getStartTime()),
                () -> assertEquals("America/Sao_Paulo", series.getTimezone()),
                () -> assertEquals(RecurrenceEndType.AFTER_OCCURRENCES, series.getEndType()),
                () -> assertEquals(10, series.getMaxOccurrences()),
                () -> assertEquals(newWeekDays, series.getWeekDays())
        );
    }

    @Test
    @DisplayName("Should preserve occurrences count when updating configuration")
    void test_55() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.registerOccurrence();
        series.registerOccurrence();

        series.updateConfiguration(
                RecurrenceFrequency.DAILY,
                2,
                LocalDate.now().plusDays(3),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertEquals(3, series.getOccurrencesCreated());
    }

    @Test
    @DisplayName("Should reject updating canceled recurrence series")
    void test_56() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.cancel();

        assertThrows(
                IllegalStateException.class,
                () -> series.updateConfiguration(
                        RecurrenceFrequency.WEEKLY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of(RecurrenceWeekDay.MONDAY)
                )
        );
    }

    @Test
    @DisplayName("Should reject updating ended recurrence series")
    void test_57() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        series.end();

        assertThrows(
                IllegalStateException.class,
                () -> series.updateConfiguration(
                        RecurrenceFrequency.WEEKLY,
                        1,
                        LocalDate.now(),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of(RecurrenceWeekDay.MONDAY)
                )
        );
    }

    @Test
    @DisplayName("Should preserve configuration when update validation fails")
    void test_58() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.DAILY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> series.updateConfiguration(
                        RecurrenceFrequency.WEEKLY,
                        1,
                        LocalDate.now().plusDays(5),
                        null,
                        "America/Sao_Paulo",
                        RecurrenceEndType.NEVER,
                        null,
                        null,
                        Set.of()
                )
        );

        assertAll(
                () -> assertEquals(RecurrenceFrequency.DAILY, series.getFrequency()),
                () -> assertEquals(1, series.getIntervalValue()),
                () -> assertEquals(RecurrenceEndType.NEVER, series.getEndType()),
                () -> assertTrue(series.getWeekDays().isEmpty())
        );
    }

    @Test
    @DisplayName("Should replace previous weekdays when updating configuration")
    void test_59() {
        RecurrenceSeries series = new RecurrenceSeries(
                createProject(),
                createUser(),
                RecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY
                )
        );

        Set<RecurrenceWeekDay> newWeekDays = Set.of(
                RecurrenceWeekDay.FRIDAY
        );

        series.updateConfiguration(
                RecurrenceFrequency.WEEKLY,
                2,
                LocalDate.now().plusDays(3),
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                newWeekDays
        );

        assertEquals(newWeekDays, series.getWeekDays());
        assertFalse(series.getWeekDays().contains(RecurrenceWeekDay.MONDAY));
        assertFalse(series.getWeekDays().contains(RecurrenceWeekDay.WEDNESDAY));
    }

}