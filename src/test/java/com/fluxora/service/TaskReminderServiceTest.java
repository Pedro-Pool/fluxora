package com.fluxora.service;

import com.fluxora.dto.request.TaskReminderRequest;
import com.fluxora.dto.response.TaskReminderConfigurationResponse;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.TaskReminderRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskReminderServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long TASK_ID = 10L;
    private static final String EMAIL = "user@email.com";

    private static final ZoneId ZONE =
            ZoneId.of("America/Sao_Paulo");

    @Mock
    private TaskReminderRepository taskReminderRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TaskReminderService taskReminderService;

    private User user;
    private Task task;
    private List<TaskReminder> reminders;

    @BeforeEach
    void setUp() {
        user = new User("Test User", EMAIL, "password-hash");
        ReflectionTestUtils.setField(user, "id", USER_ID);

        task = new Task("Test Task", "Task description");
        ReflectionTestUtils.setField(task, "id", TASK_ID);

        task.assignTo(user);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).plusDays(10),
                LocalTime.of(12, 0)
        );

        task.updateTimezone(ZONE.getId());

        reminders = new ArrayList<>();

        lenient().when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        lenient().when(taskRepository.findById(TASK_ID))
                .thenReturn(Optional.of(task));

        lenient().when(taskReminderRepository.findByTaskId(TASK_ID))
                .thenAnswer(invocation -> reminders);

        lenient().when(taskReminderRepository.save(any(TaskReminder.class)))
                .thenAnswer(invocation -> {
                    TaskReminder reminder = invocation.getArgument(0);
                    reminders.add(reminder);
                    return reminder;
                });
    }

    @Test
    @DisplayName("Should create a single pending reminder")
    void test_01() {
        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.ONE_DAY));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(1, response.reminders().size());

        TaskReminder reminder = reminders.getFirst();

        assertEquals(TaskReminderType.ONE_DAY, reminder.getReminderType());
        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());

        Instant expectedSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(ZONE)
                .toInstant()
                .minusSeconds(24 * 60 * 60L);

        assertEquals(expectedSendAt, reminder.getSendAt());
    }

    @Test
    @DisplayName("Should create multiple reminders")
    void test_02() {
        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(
                        TaskReminderType.ONE_DAY,
                        TaskReminderType.ONE_WEEK,
                        TaskReminderType.ONE_HOUR
                ));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(3, response.reminders().size());
        assertEquals(3, reminders.size());

        assertTrue(reminders.stream().allMatch(
                reminder -> reminder.getStatus() == TaskReminderStatus.PENDING
        ));

        assertEquals(
                Set.of(
                        TaskReminderType.ONE_DAY,
                        TaskReminderType.ONE_WEEK,
                        TaskReminderType.ONE_HOUR
                ),
                reminders.stream()
                        .map(TaskReminder::getReminderType)
                        .collect(java.util.stream.Collectors.toSet())
        );
    }

    @Test
    @DisplayName("Should allow clearing all pending reminders")
    void test_03() {
        reminders.add(new TaskReminder(
                task, user, TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        ));

        reminders.add(new TaskReminder(
                task, user, TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(7200)
        ));

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of());

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertTrue(response.reminders().isEmpty());

        assertTrue(reminders.stream().allMatch(
                reminder -> reminder.getStatus() == TaskReminderStatus.CANCELED
        ));

        verify(taskReminderRepository, never()).save(any(TaskReminder.class));
    }

    @Test
    @DisplayName("Should cancel only pending reminders that were removed")
    void test_04() {
        TaskReminder oneDayReminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        );

        TaskReminder oneHourReminder = new TaskReminder(
                task, user, TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(7200)
        );

        reminders.add(oneDayReminder);
        reminders.add(oneHourReminder);

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.ONE_DAY));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(TaskReminderStatus.PENDING, oneDayReminder.getStatus());
        assertEquals(TaskReminderStatus.CANCELED, oneHourReminder.getStatus());

        assertEquals(1, response.reminders().size());
        assertEquals(TaskReminderType.ONE_DAY,
                response.reminders().getFirst().reminderType());
    }

    @Test
    @DisplayName("Should preserve sent reminders when configuration changes")
    void test_05() {
        TaskReminder sentReminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        );

        sentReminder.markAsSent(Instant.now());

        TaskReminder pendingReminder = new TaskReminder(
                task, user, TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(7200)
        );

        reminders.add(sentReminder);
        reminders.add(pendingReminder);

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.ONE_WEEK));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(TaskReminderStatus.SENT, sentReminder.getStatus());
        assertEquals(TaskReminderStatus.CANCELED, pendingReminder.getStatus());

        assertTrue(reminders.stream().anyMatch(
                reminder -> reminder.getReminderType() == TaskReminderType.ONE_WEEK
                        && reminder.getStatus() == TaskReminderStatus.PENDING
        ));

        assertEquals(2, response.reminders().size());
    }

    @Test
    @DisplayName("Should not create duplicate reminders when adding another interval")
    void test_06() {
        TaskReminder existingReminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        );

        reminders.add(existingReminder);

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(
                        TaskReminderType.ONE_DAY,
                        TaskReminderType.ONE_HOUR
                ));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(2, reminders.size());

        long oneDayCount = reminders.stream()
                .filter(reminder ->
                        reminder.getReminderType() == TaskReminderType.ONE_DAY)
                .count();

        long oneHourCount = reminders.stream()
                .filter(reminder ->
                        reminder.getReminderType() == TaskReminderType.ONE_HOUR)
                .count();

        assertEquals(1, oneDayCount);
        assertEquals(1, oneHourCount);
    }
    @Test
    @DisplayName("Should calculate reminder time at due date and time")
    void test_07() {
        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(ZONE)
                .toInstant();

        assertEquals(expectedSendAt, reminders.getFirst().getSendAt());
    }

    @Test
    @DisplayName("Should use 09:00 when task has no due time")
    void test_08() {
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).plusDays(10),
                null
        );

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = task.getDueDate()
                .atTime(LocalTime.of(9, 0))
                .atZone(ZONE)
                .toInstant();

        assertEquals(expectedSendAt, reminders.getFirst().getSendAt());
    }

    @Test
    @DisplayName("Should calculate reminder using the task timezone")
    void test_09() {
        ZoneId taskZone = ZoneId.of("America/New_York");

        task.updateTimezone(taskZone.getId());

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(taskZone)
                .toInstant();

        assertEquals(expectedSendAt, reminders.getFirst().getSendAt());
    }

    @Test
    @DisplayName("Should subtract the configured interval from due date and time")
    void test_10() {
        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.TWO_HOURS));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(ZONE)
                .toInstant()
                .minusSeconds(2 * 60 * 60L);

        assertEquals(expectedSendAt, reminders.getFirst().getSendAt());
    }

    @Test
    @DisplayName("Should calculate reminder using the recurrence series timezone")
    void test_11() {
        ZoneId seriesZone = ZoneId.of("America/New_York");

        Project project = new Project(
                "Test Project",
                "Project description"
        );

        ReflectionTestUtils.setField(project, "id", 20L);

        task.assignTo(project);

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.DAILY,
                1,
                task.getDueDate(),
                task.getDueTime(),
                seriesZone.getId(),
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        ReflectionTestUtils.setField(series, "id", 30L);

        task.associateWithRecurrenceSeries(series, 1);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(30L))
                .thenReturn(List.of(task));

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(seriesZone)
                .toInstant();

        assertEquals(expectedSendAt, reminders.getFirst().getSendAt());
    }
    @Test
    @DisplayName("Should cancel reminder when its scheduled time has already passed")
    void test_12() {
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).minusDays(1),
                LocalTime.of(9, 0)
        );

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(1, reminders.size());

        assertEquals(
                TaskReminderStatus.CANCELED,
                reminders.getFirst().getStatus()
        );

        assertTrue(response.reminders().isEmpty());
    }

    @Test
    @DisplayName("Should report unavailable reminder intervals")
    void test_13() {
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).minusDays(1),
                LocalTime.of(9, 0)
        );

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(TaskReminderType.AT_DUE_TIME));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(
                List.of(TaskReminderType.AT_DUE_TIME),
                response.unavailableTypes()
        );
    }

    @Test
    @DisplayName("Should report all unavailable reminder intervals without duplicates")
    void test_14() {
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).minusDays(1),
                LocalTime.of(9, 0)
        );

        TaskReminderRequest request =
                new TaskReminderRequest(Set.of(
                        TaskReminderType.AT_DUE_TIME,
                        TaskReminderType.ONE_HOUR,
                        TaskReminderType.ONE_DAY
                ));

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(3, response.unavailableTypes().size());

        assertTrue(response.unavailableTypes().containsAll(Set.of(
                TaskReminderType.AT_DUE_TIME,
                TaskReminderType.ONE_HOUR,
                TaskReminderType.ONE_DAY
        )));

        assertEquals(3, reminders.size());

        assertTrue(reminders.stream().allMatch(
                reminder -> reminder.getStatus() == TaskReminderStatus.CANCELED
        ));
    }
    @Test
    @DisplayName("Should reject reminder configuration when user is not the assignee")
    void test_15() {
        User anotherUser = new User(
                "Another User",
                "another@email.com",
                "password-hash"
        );

        ReflectionTestUtils.setField(anotherUser, "id", 2L);

        when(userRepository.findByEmail("another@email.com"))
                .thenReturn(Optional.of(anotherUser));

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(TaskReminderType.ONE_HOUR)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> taskReminderService.configure(
                        TASK_ID,
                        request,
                        "another@email.com"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertTrue(reminders.isEmpty());
    }

    @Test
    @DisplayName("Should reject reminder consultation when user is not the assignee")
    void test_16() {
        User anotherUser = new User(
                "Another User",
                "another@email.com",
                "password-hash"
        );

        ReflectionTestUtils.setField(anotherUser, "id", 2L);

        when(userRepository.findByEmail("another@email.com"))
                .thenReturn(Optional.of(anotherUser));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> taskReminderService.findByTask(
                        TASK_ID,
                        "another@email.com"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }
    @Test
    @DisplayName("Should reject reminder configuration when user is not the assignee of a recurring occurrence")
    void test_17() {
        Project project = new Project("Test Project", "Description");
        ReflectionTestUtils.setField(project, "id", 20L);

        task.assignTo(project);

        User anotherUser = new User(
                "Another User",
                "another@email.com",
                "password-hash"
        );

        ReflectionTestUtils.setField(anotherUser, "id", 2L);

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.DAILY,
                1,
                task.getDueDate(),
                task.getDueTime(),
                ZONE.getId(),
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        ReflectionTestUtils.setField(series, "id", 30L);
        task.associateWithRecurrenceSeries(series, 1);

        when(userRepository.findByEmail("another@email.com"))
                .thenReturn(Optional.of(anotherUser));

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(TaskReminderType.ONE_HOUR)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> taskReminderService.configure(
                        TASK_ID,
                        request,
                        "another@email.com"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertTrue(reminders.isEmpty());

        verify(taskRepository, never())
                .findPendingOccurrencesByRecurrenceSeriesId(anyLong());
    }
    @Test
    @DisplayName("Should propagate reminder configuration to future pending occurrences")
    void test_18() {
        Project project = new Project("Test Project", "Description");
        ReflectionTestUtils.setField(project, "id", 20L);

        task.assignTo(project);

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.DAILY,
                1,
                task.getDueDate(),
                task.getDueTime(),
                ZONE.getId(),
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        ReflectionTestUtils.setField(series, "id", 30L);

        task.associateWithRecurrenceSeries(series, 1);

        Task futureTask = new Task("Future Task", "Description");
        ReflectionTestUtils.setField(futureTask, "id", 11L);

        futureTask.assignTo(project);
        futureTask.assignTo(user);
        futureTask.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                task.getDueDate().plusDays(1),
                task.getDueTime()
        );
        futureTask.updateTimezone(ZONE.getId());
        futureTask.associateWithRecurrenceSeries(series, 2);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(30L))
                .thenReturn(List.of(task, futureTask));

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(TaskReminderType.ONE_HOUR, TaskReminderType.ONE_DAY)
        );

        taskReminderService.configure(TASK_ID, request, EMAIL);

        List<TaskReminder> futureReminders = reminders.stream()
                .filter(reminder -> reminder.getTask().getId().equals(11L))
                .toList();

        assertEquals(2, futureReminders.size());

        assertTrue(futureReminders.stream().anyMatch(
                reminder -> reminder.getReminderType() == TaskReminderType.ONE_HOUR
        ));

        assertTrue(futureReminders.stream().anyMatch(
                reminder -> reminder.getReminderType() == TaskReminderType.ONE_DAY
        ));

        assertTrue(futureReminders.stream().allMatch(
                reminder -> reminder.getStatus() == TaskReminderStatus.PENDING
        ));

        assertEquals(
                Set.of(TaskReminderType.ONE_HOUR, TaskReminderType.ONE_DAY),
                series.getReminderTypes()
        );
    }
    @Test
    @DisplayName("Should preserve sent reminders when configuration changes")
    void test_19() {
        Instant sentAt = Instant.now();
        Instant originalSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(ZONE)
                .toInstant()
                .minus(Duration.ofHours(1));

        TaskReminder sentReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                originalSendAt
        );

        ReflectionTestUtils.setField(sentReminder, "id", 100L);
        sentReminder.markAsSent(sentAt);
        reminders.add(sentReminder);

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(
                        TaskReminderType.ONE_HOUR,
                        TaskReminderType.ONE_DAY
                )
        );

        taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(TaskReminderStatus.SENT, sentReminder.getStatus());
        assertEquals(originalSendAt, sentReminder.getSendAt());
        assertEquals(sentAt, sentReminder.getSentAt());

        assertEquals(
                1,
                reminders.stream()
                        .filter(reminder ->
                                reminder.getReminderType() == TaskReminderType.ONE_HOUR)
                        .count()
        );

        assertTrue(reminders.stream().anyMatch(
                reminder -> reminder.getReminderType() == TaskReminderType.ONE_DAY
                        && reminder.getStatus() == TaskReminderStatus.PENDING
        ));
    }
    @Test
    @DisplayName("Should not create reminders for completed or canceled occurrences")
    void test_20() {
        Project project = new Project("Test Project", "Description");
        ReflectionTestUtils.setField(project, "id", 20L);

        task.assignTo(project);

        RecurrenceSeries series = new RecurrenceSeries(
                project,
                user,
                RecurrenceFrequency.DAILY,
                1,
                task.getDueDate(),
                task.getDueTime(),
                ZONE.getId(),
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        ReflectionTestUtils.setField(series, "id", 30L);
        task.associateWithRecurrenceSeries(series, 1);

        Task completedTask = new Task("Completed Task", "Description");
        ReflectionTestUtils.setField(completedTask, "id", 11L);

        completedTask.assignTo(project);
        completedTask.assignTo(user);
        completedTask.updatePlanning(
                TaskStatus.DONE,
                TaskPriority.MEDIUM,
                task.getDueDate().plusDays(1),
                task.getDueTime()
        );
        completedTask.updateTimezone(ZONE.getId());
        completedTask.associateWithRecurrenceSeries(series, 2);

        Task canceledTask = new Task("Canceled Task", "Description");
        ReflectionTestUtils.setField(canceledTask, "id", 12L);

        canceledTask.assignTo(project);
        canceledTask.assignTo(user);
        canceledTask.updatePlanning(
                TaskStatus.CANCELED,
                TaskPriority.MEDIUM,
                task.getDueDate().plusDays(2),
                task.getDueTime()
        );
        canceledTask.updateTimezone(ZONE.getId());
        canceledTask.associateWithRecurrenceSeries(series, 3);

        when(taskRepository.findPendingOccurrencesByRecurrenceSeriesId(30L))
                .thenReturn(List.of(task));

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(TaskReminderType.ONE_HOUR)
        );

        taskReminderService.configure(TASK_ID, request, EMAIL);

        assertTrue(reminders.stream().noneMatch(
                reminder -> reminder.getTask().getId().equals(11L)
                        || reminder.getTask().getId().equals(12L)
        ));

        assertEquals(1, reminders.size());
        assertEquals(TaskReminderStatus.PENDING, reminders.getFirst().getStatus());
    }
    @Test
    @DisplayName("Should reschedule pending reminders while preserving sent reminders")
    void test_21() {
        Instant now = Instant.now();

        Instant originalSendAt = task.getDueDate()
                .atTime(task.getDueTime())
                .atZone(ZONE)
                .toInstant()
                .minus(Duration.ofHours(1));

        TaskReminder pendingReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                originalSendAt
        );

        ReflectionTestUtils.setField(pendingReminder, "id", 101L);
        reminders.add(pendingReminder);

        Instant sentAt = now.minus(Duration.ofMinutes(10));

        TaskReminder sentReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                originalSendAt.minus(Duration.ofHours(23))
        );

        ReflectionTestUtils.setField(sentReminder, "id", 102L);
        sentReminder.markAsSent(sentAt);
        reminders.add(sentReminder);

        LocalDate newDueDate = task.getDueDate().plusDays(3);
        LocalTime newDueTime = task.getDueTime().plusHours(2);

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                newDueDate,
                newDueTime
        );

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(
                        TaskReminderType.ONE_HOUR,
                        TaskReminderType.ONE_DAY
                )
        );

        taskReminderService.configure(TASK_ID, request, EMAIL);

        Instant expectedSendAt = newDueDate
                .atTime(newDueTime)
                .atZone(ZONE)
                .toInstant()
                .minus(Duration.ofHours(1));

        assertEquals(expectedSendAt, pendingReminder.getSendAt());
        assertEquals(TaskReminderStatus.PENDING, pendingReminder.getStatus());

        assertEquals(TaskReminderStatus.SENT, sentReminder.getStatus());
        assertEquals(sentAt, sentReminder.getSentAt());
    }
    @Test
    @DisplayName("Should cancel pending reminders when their send time has already passed")
    void test_22() {
        TaskReminder pendingReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().minus(Duration.ofHours(1))
        );

        ReflectionTestUtils.setField(pendingReminder, "id", 103L);
        reminders.add(pendingReminder);

        LocalDate newDueDate = LocalDate.now(ZONE);
        LocalTime newDueTime = LocalTime.of(9, 0);

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                newDueDate,
                newDueTime
        );

        TaskReminderRequest request = new TaskReminderRequest(
                Set.of(TaskReminderType.ONE_DAY)
        );

        TaskReminderConfigurationResponse response =
                taskReminderService.configure(TASK_ID, request, EMAIL);

        assertEquals(TaskReminderStatus.CANCELED, pendingReminder.getStatus());

        assertTrue(response.reminders().stream().noneMatch(
                reminder -> reminder.reminderType() == TaskReminderType.ONE_DAY
        ));

        assertTrue(response.unavailableTypes().contains(
                TaskReminderType.ONE_DAY
        ));

        assertEquals(1, reminders.size());
    }
    @Test
    @DisplayName("Should reschedule pending reminders when task due date changes")
    void test_23() {
        Instant oldSendAt = Instant.now().plusSeconds(3600);

        TaskReminder reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                oldSendAt
        );

        reminders.add(reminder);

        when(taskReminderRepository.findByTaskIdAndStatus(
                TASK_ID,
                TaskReminderStatus.PENDING
        )).thenReturn(List.of(reminder));

        LocalDate newDueDate = LocalDate.now(ZONE).plusDays(15);

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                newDueDate,
                LocalTime.of(14, 0)
        );

        Instant expectedSendAt = newDueDate
                .atTime(14, 0)
                .atZone(ZONE)
                .toInstant()
                .minusSeconds(3600);

        taskReminderService.reschedulePendingReminders(task);

        assertEquals(expectedSendAt, reminder.getSendAt());
        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());
    }
    @Test
    @DisplayName("Should cancel pending reminders when recalculated time is in the past")
    void test_24() {
        TaskReminder reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_WEEK,
                Instant.now().plusSeconds(86400)
        );

        reminders.add(reminder);

        when(taskReminderRepository.findByTaskIdAndStatus(
                TASK_ID,
                TaskReminderStatus.PENDING
        )).thenReturn(List.of(reminder));

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).minusDays(2),
                LocalTime.of(12, 0)
        );

        taskReminderService.reschedulePendingReminders(task);

        assertEquals(TaskReminderStatus.CANCELED, reminder.getStatus());
    }
    @Test
    @DisplayName("Should preserve sent reminders when rescheduling pending reminders")
    void test_25() {
        Instant originalSendAt = Instant.now().minusSeconds(3600);
        Instant sentAt = Instant.now();

        TaskReminder reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                originalSendAt
        );

        reminder.markAsSent(sentAt);

        when(taskReminderRepository.findByTaskIdAndStatus(
                TASK_ID,
                TaskReminderStatus.PENDING
        )).thenReturn(List.of());

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(ZONE).plusDays(20),
                LocalTime.of(15, 0)
        );

        taskReminderService.reschedulePendingReminders(task);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
        assertEquals(originalSendAt, reminder.getSendAt());
        assertEquals(sentAt, reminder.getSentAt());
        assertEquals(USER_ID, reminder.getUser().getId());
    }
}
