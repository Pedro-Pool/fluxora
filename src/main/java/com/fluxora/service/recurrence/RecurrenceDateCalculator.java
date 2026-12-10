package com.fluxora.service.recurrence;

import com.fluxora.entity.RecurrenceSeries;
import com.fluxora.enums.RecurrenceWeekDay;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;

@Component
public class RecurrenceDateCalculator {

    public LocalDate calculateNextDate(RecurrenceSeries series, LocalDate currentDate) {
        if (series == null) {
            throw new IllegalArgumentException("Recurrence series is mandatory");
        }

        if (currentDate == null) {
            throw new IllegalArgumentException("Current date series is mandatory");
        }

        return switch (series.getFrequency()) {
            case DAILY -> currentDate.plusDays(series.getIntervalValue());

            case WEEKLY -> calculateNextWeekDate(series, currentDate);

            case MONTHLY -> calculateNextMonthDate(series, currentDate);
        };
    }

    public LocalDate calculateDateBySequence(RecurrenceSeries series, int sequence) {
        if (series == null) {
            throw new IllegalArgumentException("Recurrence series is mandatory");
        }

        if (sequence <= 0) {
            throw new IllegalArgumentException("Recurrence sequence must be positive");
        }

        if (sequence == 1) {
            return series.getStartDate();
        }

        LocalDate currentDate = series.getStartDate();

        for (int i = 2;i <= sequence; i++) {
            currentDate = calculateNextDate(series, currentDate);
        }

        return currentDate;
    }

    private LocalDate calculateNextWeekDate(RecurrenceSeries series, LocalDate currentDate) {
        LocalDate startDate = series.getStartDate();
        int interval = series.getIntervalValue();

        return series.getWeekDays().stream()
                .map(RecurrenceWeekDay::name)
                .map(DayOfWeek::valueOf)
                .map(dayOfWeek -> findNextDate(
                        startDate, currentDate, interval, dayOfWeek
                ))
                .filter(date -> date != null)
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new IllegalStateException("No next recurrence date found"));
    }

    private LocalDate findNextDate(LocalDate startDate, LocalDate currentDate, int interval, DayOfWeek dayOfWeek) {
        LocalDate candidate = currentDate.plusDays(1);

        if (candidate.isBefore(startDate)) {
            candidate = startDate;
        }

        while (candidate.getDayOfWeek() != dayOfWeek) {
            candidate = candidate.plusDays(1);
        }

        long weeksBetween = ChronoUnit.WEEKS.between(
                startDate.with(DayOfWeek.MONDAY),
                candidate.with(DayOfWeek.MONDAY)
        );

        long remainder = weeksBetween % interval;

        if (remainder != 0) {
            candidate = candidate.plusWeeks(interval - remainder);
        }

        return candidate.isAfter(currentDate) ? candidate : null;
    }

    private LocalDate calculateNextMonthDate(RecurrenceSeries series, LocalDate currentDate) {
        LocalDate startDate = series.getStartDate();
        int interval = series.getIntervalValue();

        if (currentDate.isBefore(startDate)) {
            return startDate;
        }

        YearMonth startMonth = YearMonth.from(startDate);
        YearMonth currentMonth = YearMonth.from(currentDate);

        long monthsBetween = ChronoUnit.MONTHS.between(startMonth, currentMonth);

        long nextInterval = (monthsBetween / interval) + 1;

        YearMonth nextMonth = startMonth.plusMonths(nextInterval * interval);

        int dayOfMonth = Math.min(
                startDate.getDayOfMonth(),
                nextMonth.lengthOfMonth()
        );

        return nextMonth.atDay(dayOfMonth);
    }
}
