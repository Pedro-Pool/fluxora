package com.fluxora.service.recurrence;

import com.fluxora.entity.Category;
import com.fluxora.entity.Project;
import com.fluxora.entity.RecurrenceSeries;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskHistory;
import com.fluxora.entity.User;
import com.fluxora.enums.*;
import com.fluxora.repository.RecurrenceSeriesRepository;
import com.fluxora.repository.TaskHistoryRepository;
import com.fluxora.repository.TaskRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecurrenceServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private RecurrenceSeriesRepository recurrenceSeriesRepository;

    @Mock
    private TaskHistoryRepository taskHistoryRepository;

    @Mock
    private RecurrenceDateCalculator recurrenceDateCalculator;

    @Mock
    private EntityManager entityManager;

    @Mock
    private Project project;

    @Mock
    private User seriesCreator;

    @Mock
    private User assignee;

    @Mock
    private User completedBy;

    @Mock
    private Category category;

    private RecurrenceService recurrenceService;
    private RecurrenceSeries series;
    private Task currentTask;

    private LocalDate startDate;
    private LocalDate nextDate;
    private LocalTime dueTime;

    @BeforeEach
    void setUp() {
        recurrenceService = new RecurrenceService(
                taskRepository,
                recurrenceSeriesRepository,
                taskHistoryRepository,
                recurrenceDateCalculator,
                entityManager
        );

        startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        nextDate = startDate.plusDays(1);
        dueTime = LocalTime.of(9, 30);

        series = new RecurrenceSeries(
                project,
                seriesCreator,
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        currentTask = new Task("Review report", "Description task");
        currentTask.assignTo(project);
        currentTask.setCreatedBy(seriesCreator);
        currentTask.assignTo(assignee);
        currentTask.updatePlanning(
                null,
                TaskPriority.HIGH,
                startDate,
                dueTime
        );
        currentTask.associateWithRecurrenceSeries(series, 1);
        currentTask.completed();
    }

    private void mockSeriesLock() {
        when(recurrenceSeriesRepository.findByIdForUpdate(series.getId()))
                .thenReturn(Optional.of(series));
    }

    private void mockGenerationDependencies() {
        mockSeriesLock();

        when(recurrenceDateCalculator.calculateNextDate(series, startDate))
                .thenReturn(nextDate);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                series.getId(), 2
        )).thenReturn(Optional.empty());

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Should successfully generate the next daily occurrence")
    void test_01() {
        mockGenerationDependencies();

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertNotNull(nextTask);
        assertEquals(nextDate, nextTask.getDueDate());
        assertEquals(2, nextTask.getRecurrenceSequence());
        assertSame(series, nextTask.getRecurrenceSeries());
        assertTrue(currentTask.isNextOccurrenceGenerated());
        assertEquals(2, series.getOccurrencesCreated());

        verify(taskRepository).save(nextTask);
    }

    @Test
    @DisplayName("Should preserve fundamental data from a previous incident.")
    void test_02() {
        mockGenerationDependencies();

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertEquals(currentTask.getTitle(), nextTask.getTitle());
        assertEquals(currentTask.getDescription(), nextTask.getDescription());
        assertEquals(currentTask.getPriority(), nextTask.getPriority());
        assertSame(assignee, nextTask.getAssignee());
    }

    @Test
    @DisplayName("Should copy categories from the previous occurrence")
    void test_03() {
        mockGenerationDependencies();

        currentTask.addCategory(category);

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertEquals(1, nextTask.getCategories().size());
        assertTrue(nextTask.getCategories().contains(category));
    }

    @Test
    @DisplayName("Should preserve the schedule intended by the original creator for the series.")
    void test_04() {
        mockGenerationDependencies();

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertEquals(dueTime, nextTask.getDueTime());
        assertSame(seriesCreator, nextTask.getCreatedBy());
    }

    @Test
    @DisplayName("Should record the history of the user who completed the incident")
    void test_05() {
        mockGenerationDependencies();

        recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertSame(completedBy, history.getUser());
        assertEquals(TaskHistoryAction.CREATED, history.getAction());
        assertNotNull(history.getTask());
        assertEquals(2, history.getTask().getRecurrenceSequence());
    }

    @Test
    @DisplayName("Should reject a null current task.")
    void test_06() {
        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.generateNextOccurrence(null, completedBy)
        );
    }

    @Test
    @DisplayName("Should reject a null user who completed the task.")
    void test_07() {
        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.generateNextOccurrence(currentTask, null)
        );
    }

    @Test
    @DisplayName("Should reject a task that has not been completed.")
    void test_08() {
        mockSeriesLock();

        Task incompleteTask = new Task("Task title", "Task description");
        incompleteTask.assignTo(project);
        incompleteTask.setCreatedBy(seriesCreator);
        incompleteTask.updatePlanning(null, TaskPriority.HIGH, startDate, dueTime);
        incompleteTask.associateWithRecurrenceSeries(series, 1);

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.generateNextOccurrence(incompleteTask, completedBy)
        );
    }

    @Test
    @DisplayName("Should reject an invalid recurrence sequence.")
    void test_09() throws ReflectiveOperationException {
        mockSeriesLock();

        var field = Task.class.getDeclaredField("recurrenceSequence");
        field.setAccessible(true);
        field.set(currentTask, 0);

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.generateNextOccurrence(currentTask, completedBy)
        );
    }

    @Test
    @DisplayName("Should not generate two occurrences for the same task completion.")
    void test_10() {
        mockGenerationDependencies();

        Task firstGenerated = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                series.getId(), 2
        )).thenReturn(Optional.of(firstGenerated));

        Task secondGenerated = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertNotNull(firstGenerated);
        assertSame(firstGenerated, secondGenerated);

        verify(taskRepository, times(1)).save(firstGenerated);
        verify(taskHistoryRepository, times(1)).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should reuse the next occurrence when it already exists.")
    void test_11() {
        mockSeriesLock();

        Task existingOccurrence = new Task("Review report", "Description task");
        existingOccurrence.assignTo(project);
        existingOccurrence.setCreatedBy(seriesCreator);
        existingOccurrence.updatePlanning(
                null,
                TaskPriority.HIGH,
                nextDate,
                dueTime
        );
        existingOccurrence.associateWithRecurrenceSeries(series, 2);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                series.getId(), 2
        )).thenReturn(Optional.of(existingOccurrence));

        Task result = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertSame(existingOccurrence, result);
        assertTrue(currentTask.isNextOccurrenceGenerated());

        verify(taskRepository, never()).save(existingOccurrence);
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should not generate another occurrence when the task is already processed.")
    void test_12() {
        mockSeriesLock();

        currentTask.markNextOccurrenceGenerated();

        Task existingOccurrence = new Task("Review report", "Description task");
        existingOccurrence.assignTo(project);
        existingOccurrence.setCreatedBy(seriesCreator);
        existingOccurrence.updatePlanning(
                null,
                TaskPriority.HIGH,
                nextDate,
                dueTime
        );
        existingOccurrence.associateWithRecurrenceSeries(series, 2);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                series.getId(), 2
        )).thenReturn(Optional.of(existingOccurrence));

        Task result = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertSame(existingOccurrence, result);

        verify(taskRepository, never()).save(any(Task.class));
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should not generate an occurrence when the recurrence series is canceled.")
    void test_13() {
        mockSeriesLock();
        series.cancel();

        Task result = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertNull(result);
        assertEquals(1, series.getOccurrencesCreated());
        assertTrue(currentTask.isNextOccurrenceGenerated());

        verify(taskRepository).save(currentTask);
        verify(taskRepository, never()).save(argThat(task -> task != currentTask));
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should end the recurrence series when the maximum occurrence count is reached.")
    void test_14() {
        RecurrenceSeries limitedSeries = new RecurrenceSeries(
                project,
                seriesCreator,
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                2,
                Set.of()
        );

        Task limitedTask = new Task("Review report", "Description task");
        limitedTask.assignTo(project);
        limitedTask.setCreatedBy(seriesCreator);
        limitedTask.assignTo(assignee);
        limitedTask.updatePlanning(null, TaskPriority.HIGH, startDate, dueTime);
        limitedTask.associateWithRecurrenceSeries(limitedSeries, 1);
        limitedTask.completed();

        when(recurrenceSeriesRepository.findByIdForUpdate(limitedSeries.getId()))
                .thenReturn(Optional.of(limitedSeries));

        when(recurrenceDateCalculator.calculateNextDate(limitedSeries, startDate))
                .thenReturn(nextDate);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                limitedSeries.getId(), 2
        )).thenReturn(Optional.empty());

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Task nextTask = recurrenceService.generateNextOccurrence(
                limitedTask,
                completedBy
        );

        assertNotNull(nextTask);
        assertEquals(2, limitedSeries.getOccurrencesCreated());
        assertEquals(RecurrenceSeriesStatus.ENDED, limitedSeries.getStatus());
    }

    @Test
    @DisplayName("Should end the recurrence series when the next date exceeds the end date.")
    void test_15() {
        RecurrenceSeries datedSeries = new RecurrenceSeries(
                project,
                seriesCreator,
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.ON_DATE,
                startDate,
                null,
                Set.of()
        );

        Task datedTask = new Task("Review report", "Description task");
        datedTask.assignTo(project);
        datedTask.setCreatedBy(seriesCreator);
        datedTask.updatePlanning(null, TaskPriority.HIGH, startDate, dueTime);
        datedTask.associateWithRecurrenceSeries(datedSeries, 1);
        datedTask.completed();

        when(recurrenceSeriesRepository.findByIdForUpdate(datedSeries.getId()))
                .thenReturn(Optional.of(datedSeries));

        when(recurrenceDateCalculator.calculateNextDate(datedSeries, startDate))
                .thenReturn(nextDate);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                datedSeries.getId(), 2
        )).thenReturn(Optional.empty());

        Task result = recurrenceService.generateNextOccurrence(
                datedTask,
                completedBy
        );

        assertNull(result);
        assertEquals(RecurrenceSeriesStatus.ENDED, datedSeries.getStatus());
        assertEquals(1, datedSeries.getOccurrencesCreated());

        verify(taskRepository).save(datedTask);
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should mark the previous occurrence as already processed.")
    void test_16() {
        mockGenerationDependencies();

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertNotNull(nextTask);
        assertTrue(currentTask.isNextOccurrenceGenerated());

        verify(taskRepository).save(currentTask);
    }

    @Test
    @DisplayName("Should register the creation history of the new occurrence.")
    void test_17() {
        mockGenerationDependencies();

        Task nextTask = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertSame(nextTask, history.getTask());
        assertSame(completedBy, history.getUser());
        assertEquals(TaskHistoryAction.CREATED, history.getAction());
    }

    @Test
    @DisplayName("Should not persist a new occurrence when there is no valid next date.")
    void test_18() {
        RecurrenceSeries datedSeries = new RecurrenceSeries(
                project,
                seriesCreator,
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.ON_DATE,
                startDate,
                null,
                Set.of()
        );

        Task datedTask = new Task("Revisar relatório", "Descrição da tarefa");
        datedTask.assignTo(project);
        datedTask.setCreatedBy(seriesCreator);
        datedTask.updatePlanning(null, TaskPriority.HIGH, startDate, dueTime);
        datedTask.associateWithRecurrenceSeries(datedSeries, 1);
        datedTask.completed();

        when(recurrenceSeriesRepository.findByIdForUpdate(datedSeries.getId()))
                .thenReturn(Optional.of(datedSeries));

        when(recurrenceDateCalculator.calculateNextDate(datedSeries, startDate))
                .thenReturn(nextDate);

        when(taskRepository.findByRecurrenceSeriesIdAndSequence(
                datedSeries.getId(), 2
        )).thenReturn(Optional.empty());

        Task result = recurrenceService.generateNextOccurrence(
                datedTask,
                completedBy
        );

        assertNull(result);
        assertEquals(RecurrenceSeriesStatus.ENDED, datedSeries.getStatus());
        assertTrue(datedTask.isNextOccurrenceGenerated());

        verify(taskRepository, never()).save(argThat(task -> task != datedTask));
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should mark the task as processed when the recurrence series is inactive.")
    void test_19() {
        mockSeriesLock();
        series.end();

        Task result = recurrenceService.generateNextOccurrence(
                currentTask,
                completedBy
        );

        assertNull(result);
        assertTrue(currentTask.isNextOccurrenceGenerated());

        verify(taskRepository).save(currentTask);
        verify(taskRepository, never()).save(argThat(task -> task != currentTask));
        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
}
