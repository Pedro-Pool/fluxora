package com.fluxora.service.recurrence;


import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.*;
import com.fluxora.service.TaskReminderService;
import jakarta.persistence.EntityManager;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class RecurrenceService {

    private final TaskRepository taskRepository;
    private final RecurrenceSeriesRepository recurrenceSeriesRepository;
    private final TaskHistoryRepository taskHistoryRepository;
    private final RecurrenceDateCalculator recurrenceDateCalculator;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final RecurrenceSeriesHistoryRepository recurrenceSeriesHistoryRepository;
    private final TaskReminderService taskReminderService;
    private final EntityManager entityManager;

    public RecurrenceService(
            TaskRepository taskRepository,
            RecurrenceSeriesRepository recurrenceSeriesRepository,
            TaskHistoryRepository taskHistoryRepository,
            RecurrenceDateCalculator recurrenceDateCalculator,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            ProjectMemberRepository projectMemberRepository,
            RecurrenceSeriesHistoryRepository recurrenceSeriesHistoryRepository,
            TaskReminderService taskReminderService,
            EntityManager entityManager) {
        this.taskRepository = taskRepository;
        this.recurrenceSeriesRepository = recurrenceSeriesRepository;
        this.taskHistoryRepository = taskHistoryRepository;
        this.recurrenceDateCalculator = recurrenceDateCalculator;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.recurrenceSeriesHistoryRepository = recurrenceSeriesHistoryRepository;
        this.taskReminderService = taskReminderService;
        this.entityManager = entityManager;
    }

    public Task generateNextOccurrence(Task currentTask, User completedBy) {
        if (currentTask == null) {
            throw new IllegalArgumentException("Current task is mandatory");
        }
        if (completedBy == null) {
            throw new IllegalArgumentException("User who completed the task is mandatory");
        }

        RecurrenceSeries currentSeries = currentTask.getRecurrenceSeries();

        if (currentSeries == null) {
            return null;
        }

        RecurrenceSeries series = recurrenceSeriesRepository
                .findByIdForUpdate(currentSeries.getId())
                .orElseThrow(() -> new IllegalArgumentException("Recurrence series not found"));

        entityManager.flush();
        entityManager.refresh(currentTask);

        if (!currentTask.isCompleted()) {
            throw new IllegalStateException("Only completed tasks can generate the next occurrence");
        }

        Integer currentSequence = currentTask.getRecurrenceSequence();

        if (currentSequence == null || currentSequence <= 0
                || currentSequence == Integer.MAX_VALUE) {
            throw new IllegalStateException("Invalid recurrence sequence");
        }

        int nextSequence = currentSequence + 1;

        if (currentTask.isNextOccurrenceGenerated()) {
            return taskRepository.findByRecurrenceSeriesIdAndSequence(
                    series.getId(), nextSequence
            ).orElse(null);
        }

        Task existingOccurrence = taskRepository.findByRecurrenceSeriesIdAndSequence(
                series.getId(), nextSequence
        ).orElse(null);

        if (existingOccurrence != null) {
            currentTask.markNextOccurrenceGenerated();
            taskRepository.save(currentTask);
            return existingOccurrence;
        }

        if (!series.isActive()) {
            currentTask.markNextOccurrenceGenerated();
            taskRepository.save(currentTask);
            return null;
        }

        LocalDate nextDate = calculateNextDate(series, currentTask);

        if (nextDate == null) {
            currentTask.markNextOccurrenceGenerated();
            taskRepository.save(currentTask);
            return null;
        }

        Task nextTask = new Task(
                currentTask.getTitle(), currentTask.getDescription()
        );

        nextTask.assignTo(currentTask.getProject());
        nextTask.setCreatedBy(series.getCreatedBy());
        nextTask.assignTo(currentTask.getAssignee());

        nextTask.updatePlanning(
                null,
                currentTask.getPriority(),
                nextDate,
                currentTask.getDueTime()
        );

        nextTask.updateTimezone(series.getTimezone());

        currentTask.getCategories().forEach(nextTask::addCategory);

        series.registerOccurrence();

        if (series.getEndType() == RecurrenceEndType.AFTER_OCCURRENCES
        && series.getOccurrencesCreated() >= series.getMaxOccurrences()) {
            series.end();
        }

        nextTask.associateWithRecurrenceSeries(series, nextSequence);

        Task savedTask = taskRepository.save(nextTask);

        taskReminderService.inheritSeriesReminders(savedTask);

        TaskHistory history = new TaskHistory(
                savedTask.getProject(),
                savedTask,
                completedBy,
                TaskHistoryAction.CREATED,
                null,
                null,
                null
        );

        taskHistoryRepository.save(history);

        currentTask.markNextOccurrenceGenerated();
        taskRepository.save(currentTask);

        return savedTask;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateOccurrence(
            Task currentTask,
            User updatedBy,
            RecurrenceUpdateRequest request
    ) {
        if (currentTask == null) {
            throw new IllegalArgumentException("Current task is mandatory");
        }
        if (updatedBy == null) {
            throw new IllegalArgumentException("User who updated the recurrence is mandatory");
        }
        if (request == null) {
            throw new IllegalArgumentException("Recurrence update request is mandatory");
        }

        if (currentTask.getRecurrenceSeries() == null) {
            throw new IllegalStateException("Task is not associated with a recurrence series");
        }

        RecurrenceSeries series = recurrenceSeriesRepository
                .findByIdForUpdate(currentTask.getRecurrenceSeries().getId())
                .orElseThrow(() -> new IllegalArgumentException("Recurrence series not found"));

        if (!series.isActive()) {
            throw new IllegalStateException("Only active recurrence series can be updated");
        }

        if (currentTask.isCompleted()
        || currentTask.getStatus() == TaskStatus.CANCELED) {
            throw new IllegalStateException("Completed or canceled occurrences cannot be updated");
        }

        if (request.scope() == null) {
            throw new IllegalArgumentException("Update scope is mandatory");
        }

        User assignee = resolveAssignee(request, currentTask);


        if (request.scope() == RecurrenceUpdateScope.THIS_OCCURRENCE) {

            updateOccurrenceDetails(currentTask, request, updatedBy, assignee, true);

            updateOccurrenceCategories(currentTask, request, updatedBy.getId());

            return;
        }

        updateSeriesConfiguration(series, request, updatedBy);

        recalculatePendingOccurrences(series, currentTask.getRecurrenceSequence());

        updatePendingOccurrencesDetails(
                series, request, assignee, updatedBy, updatedBy.getId(), currentTask.getRecurrenceSequence()
        );
    }

    public void cancelOccurrence(Task currentTask, User canceledBy, RecurrenceCancellationScope scope) {
        validateCancellation(currentTask, canceledBy, scope);

        RecurrenceSeries series = recurrenceSeriesRepository
                .findByIdForUpdate(currentTask.getRecurrenceSeries().getId())
                .orElseThrow(() -> new IllegalArgumentException("Recurrence series not found"));

        if (currentTask.isCompleted()
        || currentTask.getStatus() == TaskStatus.CANCELED) {
            throw new IllegalStateException("Completed or canceled tasks cannot be canceled");
        }

        if (!series.isActive()) {
            throw new IllegalStateException("Only active recurrence series can be canceled");
        }

        TaskStatus oldStatus = currentTask.getStatus();

        currentTask.cancel();

        taskReminderService.cancelPendingReminders(currentTask);

        switch (scope) {
            case THIS_OCCURRENCE -> {
                // The series remains active
            }
            case THIS_AND_FUTURE -> {
                series.end();

                cancelFutureOccurrences(
                        series, currentTask.getRecurrenceSequence(), canceledBy
                );
            }
            case ENTIRE_SERIES -> {
                series.cancel();

                cancelAllPendingOccurrences(
                        series, currentTask, canceledBy
                );
            }
        }

        taskRepository.save(currentTask);

        TaskHistory history = new TaskHistory(
                currentTask.getProject(),
                currentTask,
                canceledBy,
                TaskHistoryAction.CANCELED,
                "status",
                oldStatus != null ? oldStatus.name() : null,
                currentTask.getStatus().name()
        );

        taskHistoryRepository.save(history);
    }

    private LocalDate calculateNextDate(RecurrenceSeries series, Task currentTask) {
        LocalDate nexDate = recurrenceDateCalculator.calculateNextDate(series, currentTask.getDueDate());

        if (!series.canGenerateNextOccurrence(nexDate)) {
            series.end();
            return null;
        }

        return nexDate;
    }

    private void validateCancellation(Task currentTask, User canceledBy, RecurrenceCancellationScope scope) {

        if (currentTask == null) {
            throw new IllegalArgumentException("Current task is mandatory");
        }

        if (canceledBy == null) {
            throw new IllegalArgumentException("User who canceled the task is mandatory");
        }

        if (scope == null) {
            throw new IllegalArgumentException("Cancellation scope is mandatory");
        }

        if (currentTask.getRecurrenceSeries() == null) {
            throw new IllegalStateException("Task is not associated with a recurrence series");
        }
    }

    private <T> T resolveValue(JsonNullable<T> field, T currentValue) {
        if (field == null || !field.isPresent()) {
            return currentValue;
        }

        return field.orElse(null);
    }

    private void updateOccurrenceDetails(
            Task task,
            RecurrenceUpdateRequest request,
            User updatedBy,
            User currentAssignee,
            boolean rescheduleReminders) {

        String oldTitle = task.getTitle();
        String oldDescription = task.getDescription();

        String oldPriority = task.getPriority() != null
                ? task.getPriority().name() : null;

        String oldDueDate = task.getDueDate() != null
                ? task.getDueDate().toString() : null;

        String oldDueTime = task.getDueTime() != null
                ? task.getDueTime().toString() : null;

        String oldAssignee = task.getAssignee() != null
                ? task.getAssignee().getId().toString() : null;

        String newTitle = resolveValue(request.title(), oldTitle);
        String newDescription = resolveValue(request.description(), oldDescription);

        TaskPriority newPriorityValue = resolveValue(request.priority(), task.getPriority());
        LocalDate newDueDateValue = resolveValue(request.dueDate(), task.getDueDate());
        LocalTime newDueTimeValue = resolveValue(request.dueTime(), task.getDueTime());

        String newAssignee = currentAssignee != null
                ? currentAssignee.getId().toString() : null;

        task.updateRecurrenceDetails(
                newTitle,
                newDescription,
                newPriorityValue,
                newDueDateValue,
                newDueTimeValue,
                currentAssignee
        );

        if (!Objects.equals(oldAssignee, newAssignee)) {
            taskReminderService.updatePendingRecipients(task);
        }

        if (rescheduleReminders
        &&(!Objects.equals(oldDueDate, newDueDateValue != null
        ? newDueDateValue.toString() : null)
        || !Objects.equals(oldDueTime, newDueTimeValue != null
        ? newDueTimeValue.toString() : null))) {
            taskReminderService.reschedulePendingReminders(task);
        }

        saveFieldHistory(task, updatedBy, "title", oldTitle, newTitle);
        saveFieldHistory(task, updatedBy, "description", oldDescription, newDescription);

        saveFieldHistory(task, updatedBy, "priority",
                oldPriority,
                newPriorityValue != null ? newPriorityValue.name() : null);

        saveFieldHistory(task, updatedBy, "dueDate",
                oldDueDate,
                newDueDateValue != null ? newDueDateValue.toString() : null);

        saveFieldHistory(task, updatedBy, "dueTime",
                oldDueTime,
                newDueTimeValue != null ? newDueTimeValue.toString() : null);

        saveFieldHistory(task, updatedBy, "assignee", oldAssignee, newAssignee);
    }

    private void updateSeriesConfiguration(
            RecurrenceSeries series,
            RecurrenceUpdateRequest request,
            User updatedBy) {

        RecurrenceFrequency oldFrequency = series.getFrequency();
        Integer oldIntervalValue = series.getIntervalValue();
        LocalDate oldStartDate = series.getStartDate();
        LocalTime oldStartTime = series.getStartTime();
        String oldTimezone = series.getTimezone();
        RecurrenceEndType oldEndType = series.getEndType();
        LocalDate oldEndDate = series.getEndDate();
        Integer oldMaxOccurrences = series.getMaxOccurrences();
        Set<RecurrenceWeekDay> oldWeekDays = series.getWeekDays();

        series.updateConfiguration(
                resolveValue(request.frequency(), series.getFrequency()),
                resolveValue(request.intervalValue(), series.getIntervalValue()),
                resolveValue(request.startDate(), series.getStartDate()),
                resolveValue(request.startTime(), series.getStartTime()),
                resolveValue(request.timezone(), series.getTimezone()),
                resolveValue(request.endType(), series.getEndType()),
                resolveValue(request.endDate(), series.getEndDate()),
                resolveValue(request.maxOccurrences(), series.getMaxOccurrences()),
                resolveValue(request.weekDays(), series.getWeekDays())
        );

        saveSeriesFieldHistory(series, updatedBy, "frequency",
                oldFrequency != null ? oldFrequency.name() : null,
                series.getFrequency() != null ? series.getFrequency().name() : null);

        saveSeriesFieldHistory(series, updatedBy, "intervalValue",
                oldIntervalValue != null ? oldIntervalValue.toString() : null,
                series.getIntervalValue() != null ? series.getIntervalValue().toString() : null);

        saveSeriesFieldHistory(series, updatedBy, "startDate",
                oldStartDate != null ? oldStartDate.toString() : null,
                series.getStartDate() != null ? series.getStartDate().toString() : null);

        saveSeriesFieldHistory(series, updatedBy, "startTime",
                oldStartTime != null ? oldStartTime.toString() : null,
                series.getStartTime() != null ? series.getStartTime().toString() : null);

        saveSeriesFieldHistory(series, updatedBy, "timezone",
                oldTimezone,
                series.getTimezone());

        saveSeriesFieldHistory(series, updatedBy, "endType",
                oldEndType != null ? oldEndType.name() : null,
                series.getEndType() != null ? series.getEndType().name() : null);

        saveSeriesFieldHistory(series, updatedBy, "endDate",
                oldEndDate != null ? oldEndDate.toString() : null,
                series.getEndDate() != null ? series.getEndDate().toString() : null);

        saveSeriesFieldHistory(series, updatedBy, "maxOccurrences",
                oldMaxOccurrences != null ? oldMaxOccurrences.toString() : null,
                series.getMaxOccurrences() != null ? series.getMaxOccurrences().toString() : null);

        String oldWeekDaysValue = oldWeekDays.stream()
                .map(Enum::name)
                .sorted()
                .collect(Collectors.joining(","));

        String newWeekDaysValue = series.getWeekDays().stream()
                .map(Enum::name)
                .sorted()
                .collect(Collectors.joining(","));

        saveSeriesFieldHistory(series, updatedBy, "weekDays", oldWeekDaysValue, newWeekDaysValue);
    }

    private void recalculatePendingOccurrences(RecurrenceSeries series, Integer fromSequence) {
        List<Task> pendingOccurrences =
                taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId());

        for (Task occurrence : pendingOccurrences) {
            Integer sequence = occurrence.getRecurrenceSequence();

            if (sequence == null || sequence <= 0) {
                throw new IllegalArgumentException("Invalid recurrence sequence");
            }

            if (sequence < fromSequence) {
                continue;
            }

            LocalDate newDueDate = recurrenceDateCalculator.calculateDateBySequence(series, sequence);

            occurrence.updateRecurrenceDetails(
                    null,
                    null,
                    null,
                    newDueDate,
                    occurrence.getDueTime(),
                    occurrence.getAssignee()
            );
        }
    }

    private void updatePendingOccurrencesDetails(
            RecurrenceSeries series,
            RecurrenceUpdateRequest request,
            User assignee,
            User updatedBy,
            Long userId,
            Integer fromSequence
    ) {
        List<Task> pendingOccurrences =
                taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId());

        for (Task occurrence : pendingOccurrences) {
            if (occurrence.getRecurrenceSequence() < fromSequence) {
                continue;
            }

            User occurrenceAssignee = request.assigneeId().isPresent()
                    ? assignee : occurrence.getAssignee();

            updateOccurrenceDetails(
                    occurrence,
                    request,
                    updatedBy,
                    occurrenceAssignee,
                    false
            );

            updateOccurrenceCategories(occurrence, request, userId);

            taskReminderService.reschedulePendingReminders(occurrence);
        }
    }

    private User resolveAssignee(RecurrenceUpdateRequest request, Task currentTask) {
        if (!request.assigneeId().isPresent()) {
            return currentTask.getAssignee();
        }

        Long assigneeId = request.assigneeId().orElse(null);

        if (assigneeId == null) {
            throw new IllegalArgumentException("Assignee is mandatory");
        }

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new IllegalArgumentException("Assignee not found"));

        Long projectId = currentTask.getProject().getId();

        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
            throw new IllegalArgumentException("Assignee must be a member of the project");
        }

        return assignee;
    }

    private void updateOccurrenceCategories(Task task, RecurrenceUpdateRequest request, Long userId) {
        if (!request.categoryIds().isPresent()) {
            return;
        }

        Set<Long> categoryIds = request.categoryIds().orElse(null);

        if (categoryIds == null) {
            throw new IllegalArgumentException("Category IDs cannot be null");
        }

        List<Category> categories = categoryRepository.findAllByUserId(userId);

        Set<Long> foundIds = categories.stream()
                .map(Category::getId)
                .filter(categoryIds::contains)
                .collect(Collectors.toSet());

        if (foundIds.size() != categoryIds.size()) {
            throw new IllegalArgumentException("One or more categories were not found");
        }

        Set<Category> selectedCategories = categories.stream()
                .filter(category -> categoryIds.contains(category.getId()))
                .collect(Collectors.toSet());

        Set<Long> oldCategoryIds = task.getCategories().stream()
                        .map(Category::getId)
                        .collect(Collectors.toSet());

        Set<Long> newCategoryIds = selectedCategories.stream()
                        .map(Category::getId)
                        .collect(Collectors.toSet());

        task.replaceCategories(selectedCategories);

        String oldCategories = oldCategoryIds.stream()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));

        String newCategories = newCategoryIds.stream()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));

        User user = userRepository.findById(userId)
                        .orElseThrow(() -> new IllegalArgumentException("User not found"));

        saveFieldHistory(
                task,
                user,
                "categories",
                oldCategories,
                newCategories
        );
    }

    private void saveFieldHistory(
            Task task,
            User updatedBy,
            String fieldName,
            String oldValue,
            String newValue
    ) {
        if (Objects.equals(oldValue, newValue)) {
            return;
        }

        taskHistoryRepository.save(new TaskHistory(
                task.getProject(),
                task,
                updatedBy,
                TaskHistoryAction.UPDATED,
                fieldName,
                oldValue,
                newValue
        ));
    }

    private void saveSeriesFieldHistory(
            RecurrenceSeries series,
            User updatedBy,
            String fieldName,
            String oldValue,
            String newValue
    ) {
        if (Objects.equals(oldValue, newValue)) {
            return;
        }

        recurrenceSeriesHistoryRepository.save(new RecurrenceSeriesHistory(
                series,
                series.getProject(),
                updatedBy,
                fieldName,
                oldValue,
                newValue
        ));
    }

    private void cancelFutureOccurrences(
            RecurrenceSeries series,
            Integer fromSequence,
            User canceledBy
    ) {
        List<Task> pendingOccurrences = taskRepository
                .findPendingOccurrencesByRecurrenceSeriesId(series.getId());

        for (Task occurrence : pendingOccurrences) {
            Integer sequence = occurrence.getRecurrenceSequence();

            if (sequence == null || sequence <= fromSequence) {
                continue;
            }

            TaskStatus oldStatus = occurrence.getStatus();

            occurrence.cancel();

            taskReminderService.cancelPendingReminders(occurrence);

            taskRepository.save(occurrence);

            TaskHistory history = new TaskHistory(
                    occurrence.getProject(),
                    occurrence,
                    canceledBy,
                    TaskHistoryAction.CANCELED,
                    "status",
                    oldStatus != null ? oldStatus.name() : null,
                    occurrence.getStatus().name()
            );

            taskHistoryRepository.save(history);
        }
    }

    private void cancelAllPendingOccurrences(
            RecurrenceSeries series,
            Task currentTask,
            User canceledBy
    ) {
        List<Task> pendingOccurrences = taskRepository
                .findPendingOccurrencesByRecurrenceSeriesId(series.getId());

        for (Task occurrence : pendingOccurrences) {
            if (occurrence == currentTask) {
                continue;
            }

            TaskStatus oldStatus = occurrence.getStatus();

            occurrence.cancel();
            taskReminderService.cancelPendingReminders(occurrence);
            taskRepository.save(occurrence);

            TaskHistory history = new TaskHistory(
                    occurrence.getProject(),
                    occurrence,
                    canceledBy,
                    TaskHistoryAction.CANCELED,
                    "status",
                    oldStatus != null ? oldStatus.name() : null,
                    occurrence.getStatus().name()
            );

            taskHistoryRepository.save(history);
        }
    }
}
