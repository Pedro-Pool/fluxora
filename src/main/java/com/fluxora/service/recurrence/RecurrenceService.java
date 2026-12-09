package com.fluxora.service.recurrence;


import com.fluxora.entity.RecurrenceSeries;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskHistory;
import com.fluxora.entity.User;
import com.fluxora.enums.RecurrenceEndType;
import com.fluxora.enums.TaskHistoryAction;
import com.fluxora.repository.RecurrenceSeriesRepository;
import com.fluxora.repository.TaskHistoryRepository;
import com.fluxora.repository.TaskRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@Transactional
public class RecurrenceService {

    private final TaskRepository taskRepository;
    private final RecurrenceSeriesRepository recurrenceSeriesRepository;
    private final TaskHistoryRepository taskHistoryRepository;
    private final RecurrenceDateCalculator recurrenceDateCalculator;
    private final EntityManager entityManager;

    public RecurrenceService(
            TaskRepository taskRepository,
            RecurrenceSeriesRepository recurrenceSeriesRepository,
            TaskHistoryRepository taskHistoryRepository,
            RecurrenceDateCalculator recurrenceDateCalculator,
            EntityManager entityManager) {
        this.taskRepository = taskRepository;
        this.recurrenceSeriesRepository = recurrenceSeriesRepository;
        this.taskHistoryRepository = taskHistoryRepository;
        this.recurrenceDateCalculator = recurrenceDateCalculator;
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

        currentTask.getCategories().forEach(nextTask::addCategory);

        series.registerOccurrence();

        if (series.getEndType() == RecurrenceEndType.AFTER_OCCURRENCES
        && series.getOccurrencesCreated() >= series.getMaxOccurrences()) {
            series.end();
        }

        nextTask.associateWithRecurrenceSeries(series, nextSequence);

        Task savedTask = taskRepository.save(nextTask);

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

    private LocalDate calculateNextDate(RecurrenceSeries series, Task currentTask) {
        LocalDate nexDate = recurrenceDateCalculator.calculateNextDate(series, currentTask.getDueDate());

        if (!series.canGenerateNextOccurrence(nexDate)) {
            series.end();
            return null;
        }

        return nexDate;
    }
}
