package com.fluxora.entity;


import com.fluxora.enums.*;
import com.fluxora.enums.converter.TaskReminderTypeConverter;
import jakarta.persistence.*;

import java.time.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "recurrence_series")
public class RecurrenceSeries {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false, updatable = false)
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RecurrenceFrequency frequency;

    @Column(name = "interval_value", nullable = false)
    private Integer intervalValue;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Enumerated(EnumType.STRING)
    @Column(name = "end_type", nullable = false, length = 25)
    private RecurrenceEndType endType;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "max_occurrences")
    private Integer maxOccurrences;

    @Column(name = "occurrences_created", nullable = false)
    private Integer occurrencesCreated = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecurrenceSeriesStatus status = RecurrenceSeriesStatus.ACTIVE;

    @ElementCollection(targetClass = RecurrenceWeekDay.class)
    @CollectionTable(
            name = "recurrence_series_week_days",
            joinColumns = @JoinColumn(name = "recurrence_series_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "week_day", nullable = false, length = 10)
    private Set<RecurrenceWeekDay> weekDays = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @ElementCollection
    @CollectionTable(
            name = "recurrence_series_reminder_types",
            joinColumns = @JoinColumn(name = "recurrence_series_id")
    )
    @Convert(converter = TaskReminderTypeConverter.class)
    @Column(name = "reminder_type", nullable = false, length = 30)
    private Set<TaskReminderType> reminderTypes = new HashSet<>();

    protected RecurrenceSeries(){}

    public RecurrenceSeries(
            Project project,
            User createdBy,
            RecurrenceFrequency frequency,
            Integer intervalValue,
            LocalDate startDate,
            LocalTime startTime,
            String timezone,
            RecurrenceEndType endType,
            LocalDate endDate,
            Integer maxOccurrences,
            Set<RecurrenceWeekDay> weekDays
    ) {
        validateRequiredFields(project, createdBy, frequency, intervalValue, startDate, timezone, endType);

        validateTimezone(timezone);
        validateStartDate(startDate, timezone);
        validateInterval(intervalValue);
        validateEndConfiguration(endType, startDate, endDate, maxOccurrences);
        validateWeekDays(frequency, weekDays);

        this.project = project;
        this.createdBy = createdBy;
        this.frequency = frequency;
        this.intervalValue = intervalValue;
        this.startDate = startDate;
        this.startTime = startTime;
        this.timezone = timezone;
        this.endType = endType;
        this.endDate = endDate;
        this.maxOccurrences = maxOccurrences;
        this.occurrencesCreated = 1;
        this.status = RecurrenceSeriesStatus.ACTIVE;
        this.weekDays = weekDays == null
        ? new HashSet<>() : new HashSet<>(weekDays);
    }

    @PrePersist
    protected void onCreate(){
        LocalDateTime now  = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }
    @PreUpdate
    protected void onUpdate(){
        updatedAt = LocalDateTime.now();
    }

    public boolean canGenerateNextOccurrence(LocalDate nextDate) {
        if (status != RecurrenceSeriesStatus.ACTIVE || nextDate == null) {
            return false;
        }

        return switch (endType) {
            case NEVER -> true;

            case AFTER_OCCURRENCES -> occurrencesCreated < maxOccurrences;

            case ON_DATE -> !nextDate.isAfter(endDate);
        };
    }

    public void registerOccurrence() {
        if (status != RecurrenceSeriesStatus.ACTIVE) {
            throw new IllegalStateException("Recurrence series is not active");
        }
        if (endType == RecurrenceEndType.AFTER_OCCURRENCES
        && occurrencesCreated >= maxOccurrences) {
            throw new IllegalStateException("Maximum occurrences reached");
        }
        if (occurrencesCreated == Integer.MAX_VALUE) {
            throw new IllegalStateException("Maximum occurrence counter reached");
        }

        occurrencesCreated++;
    }

    public void updateConfiguration(
            RecurrenceFrequency frequency,
            Integer intervalValue,
            LocalDate startDate,
            LocalTime startTime,
            String timezone,
            RecurrenceEndType endType,
            LocalDate endDate,
            Integer maxOccurrences,
            Set<RecurrenceWeekDay> weekDays
    ) {
        if (!isActive()) {
            throw new IllegalStateException("Only active recurrence series can be updated");
        }

        validateRequiredFields(
                project,
                createdBy,
                frequency,
                intervalValue,
                startDate,
                timezone,
                endType
        );

        validateTimezone(timezone);
        validateStartDate(startDate, timezone);
        validateInterval(intervalValue);
        validateEndConfiguration(endType, startDate, endDate, maxOccurrences);
        validateWeekDays(frequency, weekDays);

        this.frequency = frequency;
        this.intervalValue = intervalValue;
        this.startDate = startDate;
        this.startTime = startTime;
        this.timezone = timezone;
        this.endType = endType;
        this.endDate = endDate;
        this.maxOccurrences = maxOccurrences;
        this.weekDays = weekDays == null
                ? new HashSet<>() : new HashSet<>(weekDays);
    }

    public void cancel() {
        if (status != RecurrenceSeriesStatus.ACTIVE) {
            throw new IllegalStateException("Only active recurrence series can be canceled");
        }

        this.status = RecurrenceSeriesStatus.CANCELED;
    }

    public void end() {
        if (status != RecurrenceSeriesStatus.ACTIVE) {
            throw new IllegalStateException("Only active recurrence series can be ended");
        }

        this.status = RecurrenceSeriesStatus.ENDED;
    }

    public boolean isActive() {
        return status == RecurrenceSeriesStatus.ACTIVE;
    }

    public void addWeekDay(RecurrenceWeekDay weekDay) {
        if (frequency != RecurrenceFrequency.WEEKLY) {
            throw new IllegalStateException("Weekdays can only be added to weekly recurrence");
        }

        if (weekDay == null) {
            throw new IllegalArgumentException("Weekday cannot be null");
        }

        this.weekDays.add(weekDay);
    }

    public void removeWeekDay(RecurrenceWeekDay weekDay) {
        if (frequency != RecurrenceFrequency.WEEKLY) {
            throw new IllegalStateException("Weekdays can only be removed from weekly recurrence");
        }

        if (weekDay == null) {
            throw new IllegalArgumentException("Weekday cannot be null");
        }

        if (this.weekDays.size() <= 1
        && this.weekDays.contains(weekDay)) {
            throw new IllegalStateException("Weekly recurrence must have at least one weekday");
        }

        this.weekDays.remove(weekDay);
    }

    public void updateReminderTypes(Set<TaskReminderType> reminderTypes) {
        if (!isActive()) {
            throw new IllegalStateException("Only active recurrence series can update reminder types");
        }

        if (reminderTypes != null && reminderTypes.size() > 8) {
            throw new IllegalArgumentException("A maximum of 8 reminder types is allowed");
        }

        if (reminderTypes != null && reminderTypes.contains(null)) {
            throw new IllegalArgumentException("Reminder types cannot contain null values");
        }

        this.reminderTypes = reminderTypes == null
                ? new HashSet<>() : new HashSet<>(reminderTypes);
    }

    private void validateRequiredFields(
            Project project,
            User createdBy,
            RecurrenceFrequency frequency,
            Integer intervalValue,
            LocalDate startDate,
            String timezone,
            RecurrenceEndType endType
    ) {
        if (project == null) {
            throw new IllegalArgumentException("Project is mandatory");
        }
        if (createdBy == null) {
            throw new IllegalArgumentException("Creator is mandatory");
        }
        if (frequency == null) {
            throw new IllegalArgumentException("Frequency is mandatory");
        }
        if (intervalValue == null) {
            throw new IllegalArgumentException("Interval is mandatory");
        }
        if (startDate == null) {
            throw new IllegalArgumentException("Start date is mandatory");
        }
        if (timezone == null || timezone.isBlank()) {
            throw new IllegalArgumentException("Timezone is mandatory");
        }
        if (endType == null) {
            throw new IllegalArgumentException("End type is mandatory");
        }
    }

    private void validateTimezone(String timezone){
        if (timezone.length() > 64){
            throw new IllegalArgumentException("Timezone must have a maximum of 64 characters");
        }

        try {
            ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("Invalid timezone", exception);
        }
    }

    private void validateStartDate(LocalDate startDate, String timezone) {
        LocalDate today = LocalDate.now(ZoneId.of(timezone));

        if (startDate.isBefore(today)) {
            throw new IllegalArgumentException("Start date cannot be in the past");
        }
    }

    private void validateInterval(Integer intervalValue) {
        if (intervalValue <= 0) {
            throw new IllegalArgumentException("Interval must be greater than zero");
        }
    }

    private void validateEndConfiguration(
            RecurrenceEndType endType,
            LocalDate startDate,
            LocalDate endDate,
            Integer maxOccurrences
    ) {
        switch (endType) {
            case NEVER -> {
                if (endDate != null || maxOccurrences != null) {
                    throw new IllegalArgumentException("NEVER recurrence cannot have and date or maximum occurrences");
                }
            }

            case AFTER_OCCURRENCES -> {
                if (maxOccurrences == null || maxOccurrences <= 0 || endDate != null) {
                    throw new IllegalArgumentException("AFTER_OCCURRENCES requires a positive maximum and no end date");
                }
            }

            case ON_DATE -> {
                if (endDate == null || maxOccurrences != null) {
                    throw new IllegalArgumentException("ON_DATE requires an end date no maximum occurrences");
                }

                if (endDate.isBefore(startDate)) {
                    throw new IllegalArgumentException("End date cannot be before start date");
                }
            }
        }
    }

    private void validateWeekDays(RecurrenceFrequency frequency, Set<RecurrenceWeekDay> weekDays) {
        if (frequency == RecurrenceFrequency.WEEKLY) {
            if (weekDays == null || weekDays.isEmpty()) {
                throw new IllegalArgumentException("Weekly recurrence requires at least one weekday");
            }
        } else if (weekDays != null && !weekDays.isEmpty()) {
            throw new IllegalArgumentException("Weekdays can only be configured for weekly recurrence");
        }
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public RecurrenceFrequency getFrequency() {
        return frequency;
    }

    public Integer getIntervalValue() {
        return intervalValue;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public String getTimezone() {
        return timezone;
    }

    public RecurrenceEndType getEndType() {
        return endType;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public Integer getMaxOccurrences() {
        return maxOccurrences;
    }

    public Integer getOccurrencesCreated() {
        return occurrencesCreated;
    }

    public RecurrenceSeriesStatus getStatus() {
        return status;
    }

    public Set<RecurrenceWeekDay> getWeekDays() {
        return Set.copyOf(weekDays);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Set<TaskReminderType> getReminderTypes() {
        return Set.copyOf(reminderTypes);
    }
}
