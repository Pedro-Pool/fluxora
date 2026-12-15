package com.fluxora.service.recurrence;

import com.fluxora.dto.request.RecurrenceUpdateRequest;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.*;
import com.fluxora.service.TaskReminderService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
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
    private UserRepository userRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private RecurrenceDateCalculator recurrenceDateCalculator;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private RecurrenceSeriesHistoryRepository recurrenceSeriesHistoryRepository;

    @Mock
    private TaskReminderService taskReminderService;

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
                userRepository,
                categoryRepository,
                projectMemberRepository,
                recurrenceSeriesHistoryRepository,
                taskReminderService,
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

    private Task createOccurrence(Integer sequence, String title) {
        Task occurrence = new Task(title, "Description task");

        occurrence.assignTo(project);
        occurrence.setCreatedBy(seriesCreator);
        occurrence.assignTo(assignee);

        occurrence.updatePlanning(
                null,
                TaskPriority.HIGH,
                startDate.plusDays(sequence - 1),
                dueTime
        );

        occurrence.associateWithRecurrenceSeries(series, sequence);

        return occurrence;
    }

    private RecurrenceUpdateRequest createUpdateRequest(
            RecurrenceUpdateScope scope,
            JsonNullable<String> title,
            JsonNullable<String> description,
            JsonNullable<TaskPriority> priority,
            JsonNullable<LocalTime> dueTime,
            JsonNullable<LocalDate> startDate
    ) {
        return new RecurrenceUpdateRequest(
                scope,
                title,
                description,
                priority,
                JsonNullable.undefined(),
                dueTime,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                startDate,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );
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


    @Test
    @DisplayName("Should reject null task when canceling occurrence")
    void test_20() {
        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.cancelOccurrence(
                        null,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        verifyNoInteractions(recurrenceSeriesRepository);
        verifyNoInteractions(taskRepository);
        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject null user when canceling occurrence")
    void test_21() {
        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        null,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        verifyNoInteractions(recurrenceSeriesRepository);
        verifyNoInteractions(taskRepository);
        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject null cancellation scope")
    void test_22() {
        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        null
                )
        );

        verifyNoInteractions(recurrenceSeriesRepository);
        verifyNoInteractions(taskRepository);
        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject task without recurrence series")
    void test_23() {
        Task taskWithoutSeries = new Task(
                "Regular task",
                "Description"
        );

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.cancelOccurrence(
                        taskWithoutSeries,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        verifyNoInteractions(recurrenceSeriesRepository);
        verifyNoInteractions(taskRepository);
        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject cancellation when recurrence series does not exist")
    void test_24() {
        when(recurrenceSeriesRepository.findByIdForUpdate(series.getId()))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        verify(recurrenceSeriesRepository).findByIdForUpdate(series.getId());
        verifyNoInteractions(taskRepository);
        verifyNoInteractions(taskHistoryRepository);
    }
    @Test
    @DisplayName("Should cancel only the current occurrence")
    void test_25() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertTrue(series.isActive());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should cancel current and future occurrences")
    void test_26() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertFalse(series.isActive());
        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should cancel the entire recurrence series")
    void test_27() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.ENTIRE_SERIES
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertFalse(series.isActive());
        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should register cancellation history with the user who canceled")
    void test_28() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals(completedBy, history.getUser());
        assertEquals(TaskHistoryAction.CANCELED, history.getAction());
    }
    @Test
    @DisplayName("Should record the previous and new status in cancellation history")
    void test_29() {
        currentTask.reopen();
        TaskStatus previousStatus = currentTask.getStatus();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals("status", history.getFieldName());
        assertEquals(previousStatus.name(), history.getOldValue());
        assertEquals(TaskStatus.CANCELED.name(), history.getNewValue());
    }
    @Test
    @DisplayName("Should reject cancellation of a completed task")
    void test_30() {
        mockSeriesLock();

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        assertEquals(TaskStatus.DONE, currentTask.getStatus());
        assertTrue(series.isActive());

        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(taskHistoryRepository);
    }
    @Test
    @DisplayName("Should reject cancellation of an already canceled task")
    void test_31() {
        currentTask.reopen();
        currentTask.cancel();
        mockSeriesLock();

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertTrue(series.isActive());

        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject cancellation when recurrence series is ended")
    void test_32() {
        currentTask.reopen();
        series.end();
        mockSeriesLock();

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());

        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(taskHistoryRepository);
    }
    @Test
    @DisplayName("Should reject cancellation when recurrence series is canceled")
    void test_33() {
        currentTask.reopen();
        series.cancel();
        mockSeriesLock();

        assertThrows(
                IllegalStateException.class,
                () -> recurrenceService.cancelOccurrence(
                        currentTask,
                        completedBy,
                        RecurrenceCancellationScope.THIS_OCCURRENCE
                )
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());

        verify(taskRepository, never()).save(any(Task.class));
        verifyNoInteractions(taskHistoryRepository);
    }
    @Test
    @DisplayName("Should preserve recurrence series configuration when canceling only one occurrence")
    void test_34() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalStartDate = series.getStartDate();
        Integer originalInterval = series.getIntervalValue();
        RecurrenceFrequency originalFrequency = series.getFrequency();
        Integer originalOccurrences = series.getOccurrencesCreated();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertTrue(series.isActive());
        assertEquals(originalStartDate, series.getStartDate());
        assertEquals(originalInterval, series.getIntervalValue());
        assertEquals(originalFrequency, series.getFrequency());
        assertEquals(originalOccurrences, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should preserve canceled occurrence when ending recurrence series")
    void test_35() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should not generate next occurrence after canceling entire series")
    void test_36() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.ENTIRE_SERIES
        );

        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());
        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
        verify(taskRepository, never()).findByRecurrenceSeriesIdAndSequence(
                any(), any()
        );
    }
    @Test
    @DisplayName("Should not increment occurrence count when canceling a task")
    void test_37() {
        currentTask.reopen();
        mockSeriesLock();

        int occurrencesBefore = series.getOccurrencesCreated();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(occurrencesBefore, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should preserve recurrence sequence when canceling an occurrence")
    void test_38() {
        currentTask.reopen();
        mockSeriesLock();

        Integer originalSequence = currentTask.getRecurrenceSequence();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalSequence, currentTask.getRecurrenceSequence());
    }
    @Test
    @DisplayName("Should preserve recurrence series association when canceling an occurrence")
    void test_39() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertSame(series, currentTask.getRecurrenceSeries());
        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
    }

    @Test
    @DisplayName("Should register the correct project in cancellation history")
    void test_40() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        assertSame(project, captor.getValue().getProject());
    }
    @Test
    @DisplayName("Should register the correct task in cancellation history")
    void test_41() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        assertSame(currentTask, captor.getValue().getTask());
    }
    @Test
    @DisplayName("Should keep recurrence series active after canceling current occurrence")
    void test_42() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, series.getStatus());

        verify(taskRepository).save(currentTask);
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should preserve occurrence count when canceling entire series")
    void test_43() {
        currentTask.reopen();
        mockSeriesLock();

        int occurrencesBefore = series.getOccurrencesCreated();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.ENTIRE_SERIES
        );

        assertEquals(occurrencesBefore, series.getOccurrencesCreated());
        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());
    }

    @Test
    @DisplayName("Should record cancellation action in task history")
    void test_44() {
        currentTask.reopen();
        mockSeriesLock();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        assertEquals(TaskHistoryAction.CANCELED, captor.getValue().getAction());
    }
    @Test
    @DisplayName("Should preserve due date when canceling an occurrence")
    void test_45() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalDueDate = currentTask.getDueDate();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalDueDate, currentTask.getDueDate());
    }
    @Test
    @DisplayName("Should preserve due time when canceling an occurrence")
    void test_46() {
        currentTask.reopen();
        mockSeriesLock();

        LocalTime originalDueTime = currentTask.getDueTime();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalDueTime, currentTask.getDueTime());
    }
    @Test
    @DisplayName("Should preserve assignee when canceling an occurrence")
    void test_47() {
        currentTask.reopen();
        mockSeriesLock();

        User originalAssignee = currentTask.getAssignee();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertSame(originalAssignee, currentTask.getAssignee());
    }

    @Test
    @DisplayName("Should preserve priority when canceling an occurrence")
    void test_48() {
        currentTask.reopen();
        mockSeriesLock();

        TaskPriority originalPriority = currentTask.getPriority();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalPriority, currentTask.getPriority());
    }
    @Test
    @DisplayName("Should preserve title when canceling an occurrence")
    void test_49() {
        currentTask.reopen();
        mockSeriesLock();

        String originalTitle = currentTask.getTitle();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalTitle, currentTask.getTitle());
    }
    @Test
    @DisplayName("Should preserve description when canceling an occurrence")
    void test_50() {
        currentTask.reopen();
        mockSeriesLock();

        String originalDescription = currentTask.getDescription();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalDescription, currentTask.getDescription());
    }
    @Test
    @DisplayName("Should preserve categories when canceling an occurrence")
    void test_51() {
        currentTask.reopen();
        currentTask.addCategory(category);
        mockSeriesLock();

        Set<Category> originalCategories = currentTask.getCategories();

        recurrenceService.cancelOccurrence(
                currentTask,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(originalCategories, currentTask.getCategories());
    }
    @Test
    @DisplayName("Should register title update in occurrence history")
    void test_52() {
        currentTask.reopen();
        mockSeriesLock();

        when(assignee.getId()).thenReturn(10L);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                org.openapitools.jackson.nullable.JsonNullable.of("Updated title"),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined(),
                org.openapitools.jackson.nullable.JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(
                currentTask,
                completedBy,
                request
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("title", history.getFieldName());
        assertEquals("Review report", history.getOldValue());
        assertEquals("Updated title", history.getNewValue());
    }
    @Test
    @DisplayName("Should register description update in occurrence history")
    void test_53() {
        currentTask.reopen();
        mockSeriesLock();

        when(assignee.getId()).thenReturn(10L);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.of("Updated description"),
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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals("Updated description", currentTask.getDescription());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("description", history.getFieldName());
        assertEquals("Description task", history.getOldValue());
        assertEquals("Updated description", history.getNewValue());
    }
    @Test
    @DisplayName("Should register priority update in occurrence history")
    void test_54() {
        currentTask.reopen();
        mockSeriesLock();

        when(assignee.getId()).thenReturn(10L);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(TaskPriority.LOW),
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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals(TaskPriority.LOW, currentTask.getPriority());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("priority", history.getFieldName());
        assertEquals("HIGH", history.getOldValue());
        assertEquals("LOW", history.getNewValue());
    }
    @Test
    @DisplayName("Should register due date update in occurrence history")
    void test_55() {
        currentTask.reopen();
        mockSeriesLock();

        when(assignee.getId()).thenReturn(10L);

        LocalDate updatedDate = nextDate.plusDays(5);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(updatedDate),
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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals(updatedDate, currentTask.getDueDate());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("dueDate", history.getFieldName());
        assertEquals(startDate.toString(), history.getOldValue());
        assertEquals(updatedDate.toString(), history.getNewValue());
    }
    @Test
    @DisplayName("Should register due time update in occurrence history")
    void test_56() {
        currentTask.reopen();
        mockSeriesLock();

        when(assignee.getId()).thenReturn(10L);

        LocalTime updatedTime = LocalTime.of(14, 30);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(updatedTime),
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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals(updatedTime, currentTask.getDueTime());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("dueTime", history.getFieldName());
        assertEquals("09:30", history.getOldValue());
        assertEquals("14:30", history.getNewValue());
    }

    @Test
    @DisplayName("Should register assignee update in occurrence history")
    void test_57() {
        currentTask.reopen();
        mockSeriesLock();

        User newAssignee = mock(User.class);

        when(assignee.getId()).thenReturn(10L);
        when(newAssignee.getId()).thenReturn(20L);
        when(userRepository.findById(20L)).thenReturn(Optional.of(newAssignee));
        when(project.getId()).thenReturn(1L);
        when(projectMemberRepository.existsByProjectIdAndUserId(1L, 20L))
                .thenReturn(true);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(20L),
                JsonNullable.undefined(),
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

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertEquals(newAssignee, currentTask.getAssignee());
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("assignee", history.getFieldName());
        assertEquals("10", history.getOldValue());
        assertEquals("20", history.getNewValue());
    }
    @Test
    @DisplayName("Should register categories update in occurrence history")
    void test_58() {
        currentTask.reopen();
        mockSeriesLock();

        Category newCategory = mock(Category.class);

        when(assignee.getId()).thenReturn(10L);
        when(newCategory.getId()).thenReturn(20L);
        when(userRepository.findById(seriesCreator.getId()))
                .thenReturn(Optional.of(completedBy));
        when(categoryRepository.findAllByUserId(seriesCreator.getId()))
                .thenReturn(List.of(newCategory));

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(20L)),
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

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository).save(captor.capture());

        TaskHistory history = captor.getValue();

        assertTrue(currentTask.getCategories().contains(newCategory));
        assertEquals(TaskHistoryAction.UPDATED, history.getAction());
        assertEquals("categories", history.getFieldName());
        assertEquals("", history.getOldValue());
        assertEquals("20", history.getNewValue());
    }

    @Test
    @DisplayName("Should update details of all pending occurrences")
    void test_59() {
        currentTask.reopen();
        mockSeriesLock();

        Task futureOccurrence = createOccurrence(2, "Review report");

        when(assignee.getId()).thenReturn(10L);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, futureOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(nextDate);

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.of("Updated title"),
                JsonNullable.of("Updated description"),
                JsonNullable.of(TaskPriority.LOW),
                JsonNullable.of(LocalTime.of(14, 30)),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals("Updated title", futureOccurrence.getTitle());

        assertEquals("Updated description", currentTask.getDescription());
        assertEquals("Updated description", futureOccurrence.getDescription());

        assertEquals(TaskPriority.LOW, currentTask.getPriority());
        assertEquals(TaskPriority.LOW, futureOccurrence.getPriority());

        assertEquals(LocalTime.of(14, 30), currentTask.getDueTime());
        assertEquals(LocalTime.of(14, 30), futureOccurrence.getDueTime());
    }
    @Test
    @DisplayName("Should recalculate future occurrence dates")
    void test_60() {
        currentTask.reopen();
        mockSeriesLock();

        Task futureOccurrence = createOccurrence(2, "Review report");

        LocalDate newStartDate = startDate.plusDays(10);
        LocalDate newFutureDate = newStartDate.plusDays(1);

        when(assignee.getId()).thenReturn(10L);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, futureOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(newStartDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(newFutureDate);

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(newStartDate)
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals(newStartDate, series.getStartDate());
        assertEquals(newStartDate, currentTask.getDueDate());
        assertEquals(newFutureDate, futureOccurrence.getDueDate());
    }
    @Test
    @DisplayName("Should preserve completed occurrences when updating future occurrences")
    void test_61() {
        currentTask.reopen();
        mockSeriesLock();

        Task completedOccurrence = createOccurrence(2, "Completed task");
        completedOccurrence.completed();

        Task pendingOccurrence = createOccurrence(3, "Pending task");

        when(assignee.getId()).thenReturn(10L);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, pendingOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(2));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.of("Updated title"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals("Completed task", completedOccurrence.getTitle());
        assertEquals(TaskStatus.DONE, completedOccurrence.getStatus());

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals("Updated title", pendingOccurrence.getTitle());
    }
    @Test
    @DisplayName("Should preserve canceled occurrences when updating future occurrences")
    void test_62() {
        currentTask.reopen();
        mockSeriesLock();

        Task canceledOccurrence = createOccurrence(2, "Canceled task");
        canceledOccurrence.cancel();

        Task pendingOccurrence = createOccurrence(3, "Pending task");

        when(assignee.getId()).thenReturn(10L);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, pendingOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(2));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.of("Updated title"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals("Canceled task", canceledOccurrence.getTitle());
        assertEquals(TaskStatus.CANCELED, canceledOccurrence.getStatus());

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals("Updated title", pendingOccurrence.getTitle());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series interval")
    void test_63() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(), // title
                JsonNullable.undefined(), // description
                JsonNullable.undefined(), // priority
                JsonNullable.undefined(), // dueDate
                JsonNullable.undefined(), // dueTime
                JsonNullable.undefined(), // assigneeId
                JsonNullable.undefined(), // categoryIds
                JsonNullable.undefined(), // frequency
                JsonNullable.of(2), // intervalValue
                JsonNullable.undefined(), // startDate
                JsonNullable.undefined(), // startTime
                JsonNullable.undefined(), // timezone
                JsonNullable.undefined(), // endType
                JsonNullable.undefined(), // endDate
                JsonNullable.undefined(), // maxOccurrences
                JsonNullable.undefined()  // weekDays
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("intervalValue", history.getFieldName());
        assertEquals("1", history.getOldValue());
        assertEquals("2", history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(2, series.getIntervalValue());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series frequency")
    void test_64() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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

        recurrenceService.updateOccurrence(currentTask, completedBy, request);


        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository, times(2))
                .save(captor.capture());

        List<RecurrenceSeriesHistory> histories = captor.getAllValues();

        RecurrenceSeriesHistory frequencyHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("frequency"))
                .findFirst()
                .orElseThrow();

        RecurrenceSeriesHistory weekDaysHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("weekDays"))
                .findFirst()
                .orElseThrow();

        assertEquals("DAILY", frequencyHistory.getOldValue());
        assertEquals("WEEKLY", frequencyHistory.getNewValue());
        assertSame(completedBy, frequencyHistory.getUser());

        assertEquals("", weekDaysHistory.getOldValue());
        assertEquals("MONDAY", weekDaysHistory.getNewValue());
        assertSame(completedBy, weekDaysHistory.getUser());

        assertEquals(RecurrenceFrequency.WEEKLY, series.getFrequency());
        assertEquals(Set.of(RecurrenceWeekDay.MONDAY), series.getWeekDays());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series start date")
    void test_65() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate newStartDate = startDate.plusDays(2);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(newStartDate);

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
                JsonNullable.of(newStartDate),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("startDate", history.getFieldName());
        assertEquals(startDate.toString(), history.getOldValue());
        assertEquals(newStartDate.toString(), history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(newStartDate, series.getStartDate());
        assertEquals(newStartDate, currentTask.getDueDate());
    }

    @Test
    @DisplayName("Should preserve completed occurrences when updating series configuration")
    void test_66() {
        currentTask.reopen();
        mockSeriesLock();

        Task completedOccurrence = createOccurrence(2, "Completed task");
        completedOccurrence.completed();

        Task pendingOccurrence = createOccurrence(3, "Pending task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, pendingOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(2));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.of("Updated title"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals("Completed task", completedOccurrence.getTitle());
        assertEquals(TaskStatus.DONE, completedOccurrence.getStatus());

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals("Updated title", pendingOccurrence.getTitle());

        verify(taskHistoryRepository, never()).save(
                argThat(history -> history.getTask() == completedOccurrence)
        );
    }

    @Test
    @DisplayName("Should preserve canceled occurrences when updating series configuration")
    void test_67() {
        currentTask.reopen();
        mockSeriesLock();

        Task canceledOccurrence = createOccurrence(2, "Canceled task");
        canceledOccurrence.cancel();

        Task pendingOccurrence = createOccurrence(3, "Pending task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, pendingOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(2));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.of("Updated title"),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        assertEquals("Canceled task", canceledOccurrence.getTitle());
        assertEquals(TaskStatus.CANCELED, canceledOccurrence.getStatus());

        assertEquals("Updated title", currentTask.getTitle());
        assertEquals("Updated title", pendingOccurrence.getTitle());

        verify(taskHistoryRepository, never()).save(
                argThat(history -> history.getTask() == canceledOccurrence)
        );
    }

    @Test
    @DisplayName("Should not save history when recurrence configuration remains unchanged")
    void test_68() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(1),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        verify(recurrenceSeriesHistoryRepository, never())
                .save(any(RecurrenceSeriesHistory.class));

        assertEquals(1, series.getIntervalValue());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series start time")
    void test_69() {
        currentTask.reopen();
        mockSeriesLock();

        LocalTime newStartTime = LocalTime.of(10, 30);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(newStartTime),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("startTime", history.getFieldName());
        assertEquals(dueTime.toString(), history.getOldValue());
        assertEquals(newStartTime.toString(), history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(newStartTime, series.getStartTime());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series timezone")
    void test_70() {
        currentTask.reopen();
        mockSeriesLock();

        String newTimezone = "America/New_York";

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(newTimezone),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("timezone", history.getFieldName());
        assertEquals("America/Sao_Paulo", history.getOldValue());
        assertEquals(newTimezone, history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(newTimezone, series.getTimezone());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series end type")
    void test_71() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository, times(2))
                .save(captor.capture());

        List<RecurrenceSeriesHistory> histories = captor.getAllValues();

        RecurrenceSeriesHistory endTypeHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("endType"))
                .findFirst()
                .orElseThrow();

        RecurrenceSeriesHistory maxOccurrencesHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("maxOccurrences"))
                .findFirst()
                .orElseThrow();

        assertEquals("NEVER", endTypeHistory.getOldValue());
        assertEquals("AFTER_OCCURRENCES", endTypeHistory.getNewValue());
        assertSame(completedBy, endTypeHistory.getUser());

        assertNull(maxOccurrencesHistory.getOldValue());
        assertEquals("10", maxOccurrencesHistory.getNewValue());
        assertSame(completedBy, maxOccurrencesHistory.getUser());

        assertEquals(RecurrenceEndType.AFTER_OCCURRENCES, series.getEndType());
        assertEquals(10, series.getMaxOccurrences());
    }

    @Test
    @DisplayName("Should save history when updating recurrence series end date")
    void test_72() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate newEndDate = startDate.plusMonths(3);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(newEndDate),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository, times(2))
                .save(captor.capture());

        List<RecurrenceSeriesHistory> histories = captor.getAllValues();

        RecurrenceSeriesHistory endTypeHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("endType"))
                .findFirst()
                .orElseThrow();

        RecurrenceSeriesHistory endDateHistory = histories.stream()
                .filter(history -> history.getFieldName().equals("endDate"))
                .findFirst()
                .orElseThrow();

        assertEquals("NEVER", endTypeHistory.getOldValue());
        assertEquals("ON_DATE", endTypeHistory.getNewValue());
        assertSame(completedBy, endTypeHistory.getUser());

        assertNull(endDateHistory.getOldValue());
        assertEquals(newEndDate.toString(), endDateHistory.getNewValue());
        assertSame(completedBy, endDateHistory.getUser());

        assertEquals(RecurrenceEndType.ON_DATE, series.getEndType());
        assertEquals(newEndDate, series.getEndDate());
    }

    @Test
    @DisplayName("Should save history when updating maximum occurrences")
    void test_73() {
        currentTask.reopen();
        mockSeriesLock();

        series.updateConfiguration(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                10,
                Set.of()
        );

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(20),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("maxOccurrences", history.getFieldName());
        assertEquals("10", history.getOldValue());
        assertEquals("20", history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(20, series.getMaxOccurrences());
    }

    @Test
    @DisplayName("Should save history when updating recurrence weekdays")
    void test_74() {
        currentTask.reopen();
        mockSeriesLock();

        series.updateConfiguration(
                RecurrenceFrequency.WEEKLY,
                1,
                startDate,
                dueTime,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of(RecurrenceWeekDay.MONDAY)
        );

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(Set.of(
                        RecurrenceWeekDay.MONDAY,
                        RecurrenceWeekDay.WEDNESDAY
                ))
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("weekDays", history.getFieldName());
        assertEquals("MONDAY", history.getOldValue());
        assertEquals("MONDAY,WEDNESDAY", history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(
                Set.of(RecurrenceWeekDay.MONDAY, RecurrenceWeekDay.WEDNESDAY),
                series.getWeekDays()
        );
    }


    @Test
    @DisplayName("Should save only frequency history when frequency changes")
    void test_75() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("frequency", history.getFieldName());
        assertEquals("DAILY", history.getOldValue());
        assertEquals("MONTHLY", history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(RecurrenceFrequency.MONTHLY, series.getFrequency());
    }

    @Test
    @DisplayName("Should save only interval history when interval changes")
    void test_76() {
        currentTask.reopen();
        mockSeriesLock();

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate);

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
                JsonNullable.of(3),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, completedBy, request);

        ArgumentCaptor<RecurrenceSeriesHistory> captor =
                ArgumentCaptor.forClass(RecurrenceSeriesHistory.class);

        verify(recurrenceSeriesHistoryRepository).save(captor.capture());

        RecurrenceSeriesHistory history = captor.getValue();

        assertEquals("intervalValue", history.getFieldName());
        assertEquals("1", history.getOldValue());
        assertEquals("3", history.getNewValue());
        assertSame(completedBy, history.getUser());

        assertEquals(3, series.getIntervalValue());
    }
    @Test
    @DisplayName("Should preserve dates of occurrences before the selected occurrence")
    void test_77() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalFirstDueDate = currentTask.getDueDate();
        LocalDate newStartDate = startDate.plusDays(10);

        Task selectedOccurrence = createOccurrence(2, "Selected task");
        Task futureOccurrence = createOccurrence(3, "Future task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(selectedOccurrence, futureOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(newStartDate.plusDays(1));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(newStartDate.plusDays(2));

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(), // title
                JsonNullable.undefined(), // description
                JsonNullable.undefined(), // priority
                JsonNullable.undefined(), // dueDate
                JsonNullable.undefined(), // dueTime
                JsonNullable.undefined(), // assigneeId
                JsonNullable.undefined(), // categoryIds
                JsonNullable.undefined(), // frequency
                JsonNullable.undefined(), // intervalValue
                JsonNullable.of(newStartDate), // startDate
                JsonNullable.undefined(), // startTime
                JsonNullable.undefined(), // timezone
                JsonNullable.undefined(), // endType
                JsonNullable.undefined(), // endDate
                JsonNullable.undefined(), // maxOccurrences
                JsonNullable.undefined()  // weekDays
        );

        recurrenceService.updateOccurrence(selectedOccurrence, completedBy, request);

        assertEquals(originalFirstDueDate, currentTask.getDueDate());

        assertEquals(newStartDate.plusDays(1), selectedOccurrence.getDueDate());
        assertEquals(newStartDate.plusDays(2), futureOccurrence.getDueDate());

        assertEquals(newStartDate, series.getStartDate());
    }
    @Test
    @DisplayName("Should preserve previous occurrences when updating start date from last occurrence")
    void test_78() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalDueDate = currentTask.getDueDate();
        Task lastOccurrence = createOccurrence(3, "Last task");
        LocalDate newStartDate = startDate.plusDays(10);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(lastOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(newStartDate.plusDays(2));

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
                JsonNullable.of(newStartDate),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(lastOccurrence, completedBy, request);

        assertEquals(originalDueDate, currentTask.getDueDate());
        assertEquals(newStartDate.plusDays(2), lastOccurrence.getDueDate());
        assertEquals(newStartDate, series.getStartDate());
    }
    @Test
    @DisplayName("Should recalculate only selected and future occurrences when updating start date")
    void test_79() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalStartDate = series.getStartDate();
        LocalDate originalDueDate = currentTask.getDueDate();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        LocalDate newStartDate = originalStartDate.plusDays(5);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(newStartDate.plusDays(1));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(newStartDate.plusDays(2));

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
                JsonNullable.of(newStartDate),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(secondOccurrence, completedBy, request);

        assertEquals(originalDueDate, currentTask.getDueDate());
        assertEquals(newStartDate.plusDays(1), secondOccurrence.getDueDate());
        assertEquals(newStartDate.plusDays(2), thirdOccurrence.getDueDate());

        assertEquals(newStartDate, series.getStartDate());
    }
    @Test
    @DisplayName("Should recalculate future occurrence dates when updating frequency and interval")
    void test_80() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate originalDueDate = currentTask.getDueDate();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(startDate.plusDays(14));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(28));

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
                JsonNullable.of(2),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(Set.of(RecurrenceWeekDay.MONDAY))
        );

        recurrenceService.updateOccurrence(secondOccurrence, completedBy, request);

        assertEquals(originalDueDate, currentTask.getDueDate());
        assertEquals(startDate.plusDays(14), secondOccurrence.getDueDate());
        assertEquals(startDate.plusDays(28), thirdOccurrence.getDueDate());

        assertEquals(RecurrenceFrequency.WEEKLY, series.getFrequency());
        assertEquals(2, series.getIntervalValue());
    }
    @Test
    @DisplayName("Should cancel selected and future occurrences")
    void test_81() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        recurrenceService.cancelOccurrence(
                secondOccurrence,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(TaskStatus.CANCELED, secondOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, thirdOccurrence.getStatus());

        assertFalse(series.isActive());

        verify(taskHistoryRepository, times(2)).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should preserve previous occurrences when canceling this and future")
    void test_82() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        recurrenceService.cancelOccurrence(
                thirdOccurrence,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(TaskStatus.TODO, secondOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, thirdOccurrence.getStatus());

        assertFalse(series.isActive());

        verify(taskHistoryRepository, times(1)).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should save history for every canceled future occurrence")
    void test_83() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");
        Task fourthOccurrence = createOccurrence(4, "Fourth task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(
                        currentTask,
                        secondOccurrence,
                        thirdOccurrence,
                        fourthOccurrence
                ));

        recurrenceService.cancelOccurrence(
                secondOccurrence,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(TaskStatus.CANCELED, secondOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, thirdOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, fourthOccurrence.getStatus());

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(3)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        assertTrue(histories.stream().allMatch(
                history -> history.getAction() == TaskHistoryAction.CANCELED
        ));

        assertTrue(histories.stream().allMatch(
                history -> "status".equals(history.getFieldName())
        ));
    }
    @Test
    @DisplayName("Should preserve completed future occurrences when canceling this and future")
    void test_84() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");

        Task completedOccurrence = createOccurrence(3, "Completed task");
        completedOccurrence.completed();

        Task fourthOccurrence = createOccurrence(4, "Fourth task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(
                        currentTask,
                        secondOccurrence,
                        fourthOccurrence
                ));

        recurrenceService.cancelOccurrence(
                secondOccurrence,
                completedBy,
                RecurrenceCancellationScope.THIS_AND_FUTURE
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(TaskStatus.CANCELED, secondOccurrence.getStatus());
        assertEquals(TaskStatus.DONE, completedOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, fourthOccurrence.getStatus());

        assertFalse(series.isActive());

        verify(taskHistoryRepository, times(2)).save(any(TaskHistory.class));

        verify(taskHistoryRepository, never()).save(
                argThat(history -> history.getTask() == completedOccurrence)
        );
    }
    @Test
    @DisplayName("Should cancel only selected occurrence and keep recurrence series active")
    void test_85() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        recurrenceService.cancelOccurrence(
                secondOccurrence,
                completedBy,
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertEquals(TaskStatus.TODO, currentTask.getStatus());
        assertEquals(TaskStatus.CANCELED, secondOccurrence.getStatus());
        assertEquals(TaskStatus.TODO, thirdOccurrence.getStatus());

        assertTrue(series.isActive());

        verify(taskRepository).save(secondOccurrence);

        verify(taskHistoryRepository, times(1)).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should cancel all occurrences and recurrence series")
    void test_86() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");
        Task fourthOccurrence = createOccurrence(4, "Fourth task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(
                        currentTask,
                        secondOccurrence,
                        thirdOccurrence,
                        fourthOccurrence
                ));

        recurrenceService.cancelOccurrence(
                secondOccurrence,
                completedBy,
                RecurrenceCancellationScope.ENTIRE_SERIES
        );

        assertEquals(TaskStatus.CANCELED, currentTask.getStatus());
        assertEquals(TaskStatus.CANCELED, secondOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, thirdOccurrence.getStatus());
        assertEquals(TaskStatus.CANCELED, fourthOccurrence.getStatus());

        assertFalse(series.isActive());
        assertEquals(RecurrenceSeriesStatus.CANCELED, series.getStatus());

        verify(taskHistoryRepository, times(4)).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should update pending reminder recipients only for selected occurrence")
    void test_87() {
        currentTask.reopen();
        mockSeriesLock();

        User newAssignee = new User("New Assignee", "new@email.com", "hash");
        ReflectionTestUtils.setField(newAssignee, "id", 2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(newAssignee));
        when(projectMemberRepository.existsByProjectIdAndUserId(
                project.getId(), 2L
        )).thenReturn(true);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(2L),
                JsonNullable.undefined(),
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

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        assertEquals(newAssignee, currentTask.getAssignee());

        verify(taskReminderService).updatePendingRecipients(currentTask);
        verify(taskReminderService, never()).reschedulePendingReminders(any());
    }
    @Test
    @DisplayName("Should preserve sent reminders when selected occurrence assignee changes")
    void test_88() {
        currentTask.reopen();
        mockSeriesLock();

        User newAssignee = new User("New Assignee", "new@email.com", "hash");
        ReflectionTestUtils.setField(newAssignee, "id", 2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(newAssignee));
        when(projectMemberRepository.existsByProjectIdAndUserId(
                project.getId(), 2L
        )).thenReturn(true);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(2L),
                JsonNullable.undefined(),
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

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        verify(taskReminderService).updatePendingRecipients(currentTask);
    }
    @Test
    @DisplayName("Should reschedule pending reminders when selected occurrence due date changes")
    void test_89() {
        currentTask.reopen();
        mockSeriesLock();

        LocalDate newDueDate = startDate.plusDays(5);

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(newDueDate),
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
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        assertEquals(newDueDate, currentTask.getDueDate());

        verify(taskReminderService).reschedulePendingReminders(currentTask);
        verify(taskReminderService, never()).updatePendingRecipients(any());
    }
    @Test
    @DisplayName("Should update pending reminder recipients for all future occurrences")
    void test_90() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        User newAssignee = new User("New Assignee", "new@email.com", "hash");
        ReflectionTestUtils.setField(newAssignee, "id", 2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(newAssignee));
        when(projectMemberRepository.existsByProjectIdAndUserId(
                project.getId(), 2L
        )).thenReturn(true);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(2L),
                JsonNullable.undefined(),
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

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        assertEquals(newAssignee, currentTask.getAssignee());
        assertEquals(newAssignee, secondOccurrence.getAssignee());
        assertEquals(newAssignee, thirdOccurrence.getAssignee());

        verify(taskReminderService).updatePendingRecipients(currentTask);
        verify(taskReminderService).updatePendingRecipients(secondOccurrence);
        verify(taskReminderService).updatePendingRecipients(thirdOccurrence);
    }
    @Test
    @DisplayName("Should preserve sent reminder recipients when updating future occurrences")
    void test_91() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");

        User newAssignee = new User("New Assignee", "new@email.com", "hash");
        ReflectionTestUtils.setField(newAssignee, "id", 2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(newAssignee));
        when(projectMemberRepository.existsByProjectIdAndUserId(
                project.getId(), 2L
        )).thenReturn(true);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence));

        RecurrenceUpdateRequest request = new RecurrenceUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(2L),
                JsonNullable.undefined(),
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

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        verify(taskReminderService).updatePendingRecipients(currentTask);
        verify(taskReminderService).updatePendingRecipients(secondOccurrence);
    }
    @Test
    @DisplayName("Should reschedule pending reminders for all future occurrences")
    void test_92() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 1))
                .thenReturn(startDate.plusDays(10));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 2))
                .thenReturn(startDate.plusDays(11));

        when(recurrenceDateCalculator.calculateDateBySequence(series, 3))
                .thenReturn(startDate.plusDays(12));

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
                JsonNullable.of(startDate.plusDays(10)),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        verify(taskReminderService).reschedulePendingReminders(currentTask);
        verify(taskReminderService).reschedulePendingReminders(secondOccurrence);
        verify(taskReminderService).reschedulePendingReminders(thirdOccurrence);
    }
    @Test
    @DisplayName("Should update due time and reschedule reminders for the selected occurrence only")
    void test_93() {
        currentTask.reopen();
        mockSeriesLock();

        LocalTime newDueTime = LocalTime.of(14, 30);

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(newDueTime),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        assertEquals(newDueTime, currentTask.getDueTime());

        verify(taskReminderService).reschedulePendingReminders(currentTask);
    }

    @Test
    @DisplayName("Should remove due time and reschedule reminders for the selected occurrence")
    void test_94() {
        currentTask.reopen();
        mockSeriesLock();

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_OCCURRENCE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        assertNull(currentTask.getDueTime());

        verify(taskReminderService).reschedulePendingReminders(currentTask);
    }

    @Test
    @DisplayName("Should update due time and reschedule reminders for all future occurrences")
    void test_95() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        LocalTime newDueTime = LocalTime.of(15, 45);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(newDueTime),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);

        verify(taskReminderService, times(3))
                .reschedulePendingReminders(taskCaptor.capture());

        List<Task> rescheduledTasks = taskCaptor.getAllValues();

        assertSame(currentTask, rescheduledTasks.get(0));
        assertSame(secondOccurrence, rescheduledTasks.get(1));
        assertSame(thirdOccurrence, rescheduledTasks.get(2));
    }

    @Test
    @DisplayName("Should remove due time and reschedule reminders for all future occurrences")
    void test_96() {
        currentTask.reopen();
        mockSeriesLock();

        Task secondOccurrence = createOccurrence(2, "Second task");
        Task thirdOccurrence = createOccurrence(3, "Third task");

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(series.getId()))
                .thenReturn(List.of(currentTask, secondOccurrence, thirdOccurrence));

        RecurrenceUpdateRequest request = createUpdateRequest(
                RecurrenceUpdateScope.THIS_AND_FUTURE,
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.undefined(),
                JsonNullable.of(null),
                JsonNullable.undefined()
        );

        recurrenceService.updateOccurrence(currentTask, seriesCreator, request);

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);

        verify(taskReminderService, times(3))
                .reschedulePendingReminders(taskCaptor.capture());

        List<Task> rescheduledTasks = taskCaptor.getAllValues();

        assertSame(currentTask, rescheduledTasks.get(0));
        assertSame(secondOccurrence, rescheduledTasks.get(1));
        assertSame(thirdOccurrence, rescheduledTasks.get(2));
    }

}
