package com.fluxora.service;

import com.fluxora.entity.Task;
import com.fluxora.entity.TaskReminder;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.repository.TaskReminderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskReminderSchedulerTest {

    private static final Long USER_ID = 1L;
    private static final Long TASK_ID = 10L;
    private static final Long REMINDER_ID = 100L;

    @Mock
    private TaskReminderRepository taskReminderRepository;

    @Mock
    private TaskReminderProcessingService taskReminderProcessingService;

    @InjectMocks
    private TaskReminderScheduler taskReminderScheduler;

    private User user;
    private Task task;
    private TaskReminder reminder;
    private List<TaskReminder> reminders;

    @BeforeEach
    void setUp() {

        user = new User(
                "Test User",
                "user@email.com",
                "password-hash"
        );

        ReflectionTestUtils.setField(user, "id", USER_ID);

        task = new Task("Test Task", "Task description");
        ReflectionTestUtils.setField(task, "id", TASK_ID);

        task.assignTo(user);

        reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().minusSeconds(60)
        );

        ReflectionTestUtils.setField(reminder, "id", REMINDER_ID);

        reminders = new ArrayList<>();
    }
    @Test
    @DisplayName("Should fetch and process due reminders")
    void test_01() {

        reminders.add(reminder);

        when(taskReminderRepository.findDueReminders(
                eq(TaskReminderStatus.PENDING),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderRepository).findDueReminders(
                eq(TaskReminderStatus.PENDING),
                any(Instant.class)
        );

        verify(taskReminderProcessingService).processReminder(REMINDER_ID);
    }

    @Test
    @DisplayName("Should search only pending reminders")
    void test_02() {

        when(taskReminderRepository.findDueReminders(
                eq(TaskReminderStatus.PENDING),
                any(Instant.class)
        )).thenReturn(List.of());

        taskReminderScheduler.processDueReminders();

        verify(taskReminderRepository).findDueReminders(
                eq(TaskReminderStatus.PENDING),
                any(Instant.class)
        );
    }

    @Test
    @DisplayName("Should process a single due reminder")
    void test_03() {

        reminders.add(reminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderProcessingService, times(1))
                .processReminder(REMINDER_ID);
    }

    @Test
    @DisplayName("Should process multiple due reminders")
    void test_04() {

        TaskReminder secondReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                Instant.now().minusSeconds(120)
        );

        ReflectionTestUtils.setField(secondReminder, "id", 101L);

        reminders.add(reminder);
        reminders.add(secondReminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderProcessingService).processReminder(REMINDER_ID);
        verify(taskReminderProcessingService).processReminder(101L);
        verify(taskReminderProcessingService, times(2))
                .processReminder(anyLong());
    }

    @Test
    @DisplayName("Should not process reminders when none are due")
    void test_05() {

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(List.of());

        taskReminderScheduler.processDueReminders();

        verifyNoInteractions(taskReminderProcessingService);
    }

    @Test
    @DisplayName("Should continue processing after a reminder fails")
    void test_06() {

        TaskReminder secondReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                Instant.now().minusSeconds(120)
        );

        ReflectionTestUtils.setField(secondReminder, "id", 101L);

        reminders.add(reminder);
        reminders.add(secondReminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        doThrow(new RuntimeException("Processing error"))
                .when(taskReminderProcessingService)
                .processReminder(REMINDER_ID);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderProcessingService).processReminder(REMINDER_ID);
        verify(taskReminderProcessingService).processReminder(101L);
    }
    @Test
    @DisplayName("Should process subsequent reminders after a failure")
    void test_07() {

        TaskReminder secondReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                Instant.now().minusSeconds(120)
        );

        ReflectionTestUtils.setField(secondReminder, "id", 101L);

        reminders.add(reminder);
        reminders.add(secondReminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        doThrow(new RuntimeException("Processing error"))
                .when(taskReminderProcessingService)
                .processReminder(REMINDER_ID);

        taskReminderScheduler.processDueReminders();

        InOrder inOrder = inOrder(taskReminderProcessingService);

        inOrder.verify(taskReminderProcessingService)
                .processReminder(REMINDER_ID);

        inOrder.verify(taskReminderProcessingService)
                .processReminder(101L);
    }

    @Test
    @DisplayName("Should not propagate processing exception")
    void test_08() {

        reminders.add(reminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        doThrow(new RuntimeException("Processing error"))
                .when(taskReminderProcessingService)
                .processReminder(REMINDER_ID);

        assertDoesNotThrow(
                () -> taskReminderScheduler.processDueReminders()
        );
    }

    @Test
    @DisplayName("Should process reminders using their correct identifiers")
    void test_09() {

        TaskReminder secondReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.THIRTY_MINUTES,
                Instant.now().minusSeconds(180)
        );

        ReflectionTestUtils.setField(secondReminder, "id", 102L);

        reminders.add(reminder);
        reminders.add(secondReminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderProcessingService).processReminder(REMINDER_ID);
        verify(taskReminderProcessingService).processReminder(102L);
    }

    @Test
    @DisplayName("Should process every reminder returned by repository")
    void test_10() {

        TaskReminder secondReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_HOUR,
                Instant.now().minusSeconds(120)
        );

        TaskReminder thirdReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().minusSeconds(180)
        );

        ReflectionTestUtils.setField(secondReminder, "id", 101L);
        ReflectionTestUtils.setField(thirdReminder, "id", 102L);

        reminders.add(reminder);
        reminders.add(secondReminder);
        reminders.add(thirdReminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderProcessingService, times(3))
                .processReminder(anyLong());
    }

    @Test
    @DisplayName("Should execute processing only once for each scheduler invocation")
    void test_11() {

        reminders.add(reminder);

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(reminders);

        taskReminderScheduler.processDueReminders();

        verify(taskReminderRepository, times(1)).findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        );

        verify(taskReminderProcessingService, times(1))
                .processReminder(REMINDER_ID);
    }

    @Test
    @DisplayName("Should fetch due reminders using current instant")
    void test_12() {

        Instant beforeExecution = Instant.now();

        when(taskReminderRepository.findDueReminders(
                any(TaskReminderStatus.class),
                any(Instant.class)
        )).thenReturn(List.of());

        taskReminderScheduler.processDueReminders();

        Instant afterExecution = Instant.now();

        ArgumentCaptor<Instant> captor =
                ArgumentCaptor.forClass(Instant.class);

        verify(taskReminderRepository).findDueReminders(
                eq(TaskReminderStatus.PENDING),
                captor.capture()
        );

        assertFalse(captor.getValue().isBefore(beforeExecution));
        assertFalse(captor.getValue().isAfter(afterExecution));
    }
}