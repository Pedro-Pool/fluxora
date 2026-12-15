package com.fluxora.service;

import com.fluxora.entity.Notification;
import com.fluxora.entity.Task;
import com.fluxora.entity.TaskReminder;
import com.fluxora.entity.User;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskStatus;
import com.fluxora.repository.NotificationRepository;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskReminderProcessingServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long TASK_ID = 10L;
    private static final Long REMINDER_ID = 100L;
    private static final String EMAIL = "user@email.com";

    private static final ZoneId ZONE =
            ZoneId.of("America/Sao_Paulo");

    @Mock
    private TaskReminderRepository taskReminderRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private TaskReminderProcessingService taskReminderProcessingService;

    private User user;
    private Task task;
    private TaskReminder reminder;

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

        reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().minusSeconds(60)
        );

        ReflectionTestUtils.setField(reminder, "id", REMINDER_ID);
    }
    @Test
    @DisplayName("Should create notification and mark reminder as sent")
    void test_01() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
        assertNotNull(reminder.getSentAt());

        verify(notificationRepository).save(any(Notification.class));
        verify(taskReminderRepository).save(reminder);
    }

    @Test
    @DisplayName("Should not process reminder when it does not exist")
    void test_02() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.empty());

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verifyNoInteractions(notificationRepository);
        verify(taskReminderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not process reminder when it is already sent")
    void test_03() {

        reminder.markAsSent(Instant.now());

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verifyNoInteractions(notificationRepository);
        verify(taskReminderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not process reminder when it is canceled")
    void test_04() {

        reminder.cancel();

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verifyNoInteractions(notificationRepository);
        verify(taskReminderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not process reminder when send time has not arrived")
    void test_05() {

        TaskReminder futureReminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        );

        ReflectionTestUtils.setField(futureReminder, "id", REMINDER_ID);

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(futureReminder));

        taskReminderProcessingService.processReminder(REMINDER_ID);

        assertEquals(TaskReminderStatus.PENDING, futureReminder.getStatus());

        verifyNoInteractions(notificationRepository);
        verify(taskReminderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should not create duplicate notification")
    void test_06() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(true);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());

        verify(notificationRepository, never()).save(any());
        verify(taskReminderRepository).save(reminder);
    }
    @Test
    @DisplayName("Should propagate exception when notification creation fails")
    void test_07() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        when(notificationRepository.save(any(Notification.class)))
                .thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> taskReminderProcessingService.processReminder(REMINDER_ID)
        );

        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());

        verify(taskReminderRepository, never()).save(reminder);
    }

    @Test
    @DisplayName("Should propagate exception when saving reminder fails")
    void test_08() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        doThrow(new RuntimeException("Database error"))
                .when(taskReminderRepository).save(reminder);

        assertThrows(
                RuntimeException.class,
                () -> taskReminderProcessingService.processReminder(REMINDER_ID)
        );

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());

        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    @DisplayName("Should send notification to reminder assignee")
    void test_09() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(notificationRepository).existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        );
    }

    @Test
    @DisplayName("Should create notification with correct task identification")
    void test_10() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        Notification notification = captor.getValue();

        assertEquals(TASK_ID, notification.getTaskId());
        assertEquals("Task reminder", notification.getTitle());
        assertEquals(
                "Your task \"Test Task\" is due",
                notification.getMessage()
        );
        assertEquals(user, notification.getUser());
        assertEquals(reminder, notification.getReminder());
    }

    @Test
    @DisplayName("Should not create notification when reminder is already processed")
    void test_11() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(true);

        taskReminderProcessingService.processReminder(REMINDER_ID);
        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(notificationRepository, never()).save(any());
        verify(taskReminderRepository).save(reminder);
    }

    @Test
    @DisplayName("Should mark reminder as sent only after notification is saved")
    void test_12() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        InOrder inOrder = inOrder(
                notificationRepository,
                taskReminderRepository
        );

        taskReminderProcessingService.processReminder(REMINDER_ID);

        inOrder.verify(notificationRepository).save(any(Notification.class));
        inOrder.verify(taskReminderRepository).save(reminder);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
    }
    @Test
    @DisplayName("Should use updated reminder recipient when creating notification")
    void test_13() {

        User newAssignee = new User(
                "New Assignee",
                "new@email.com",
                "password-hash"
        );

        ReflectionTestUtils.setField(newAssignee, "id", 2L);

        task.assignTo(newAssignee);

        TaskReminder updatedReminder = new TaskReminder(
                task,
                newAssignee,
                TaskReminderType.ONE_DAY,
                Instant.now().minusSeconds(60)
        );

        ReflectionTestUtils.setField(updatedReminder, "id", REMINDER_ID);

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(updatedReminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, 2L
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        assertEquals(newAssignee, captor.getValue().getUser());
    }

    @Test
    @DisplayName("Should create notification with creation timestamp")
    void test_14() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        assertNotNull(captor.getValue().getCreatedAt());
    }

    @Test
    @DisplayName("Should register sent timestamp within processing interval")
    void test_15() {

        Instant beforeProcessing = Instant.now();

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        Instant afterProcessing = Instant.now();

        assertNotNull(reminder.getSentAt());

        assertFalse(reminder.getSentAt().isBefore(beforeProcessing));
        assertFalse(reminder.getSentAt().isAfter(afterProcessing));
    }

    @Test
    @DisplayName("Should preserve original reminder send time after processing")
    void test_16() {

        Instant originalSendAt = reminder.getSendAt();

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        assertEquals(originalSendAt, reminder.getSendAt());
        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
    }

    @Test
    @DisplayName("Should lock reminder before processing")
    void test_17() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(taskReminderRepository, times(1))
                .findByIdForUpdate(REMINDER_ID);
    }

    @Test
    @DisplayName("Should propagate exception when locking reminder fails")
    void test_18() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> taskReminderProcessingService.processReminder(REMINDER_ID)
        );

        verifyNoInteractions(notificationRepository);
        verify(taskReminderRepository, never()).save(any());
    }
    @Test
    @DisplayName("Should propagate exception when checking duplicate notification fails")
    void test_19() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenThrow(new RuntimeException("Database error"));

        assertThrows(
                RuntimeException.class,
                () -> taskReminderProcessingService.processReminder(REMINDER_ID)
        );

        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());

        verify(notificationRepository, never()).save(any());
        verify(taskReminderRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should save notification exactly once during processing")
    void test_20() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(notificationRepository, times(1))
                .save(any(Notification.class));
    }

    @Test
    @DisplayName("Should save reminder exactly once during processing")
    void test_21() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(taskReminderRepository, times(1))
                .save(reminder);
    }

    @Test
    @DisplayName("Should mark reminder as sent when notification already exists")
    void test_22() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(true);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
        assertNotNull(reminder.getSentAt());

        verify(notificationRepository, never()).save(any());
        verify(taskReminderRepository).save(reminder);
    }

    @Test
    @DisplayName("Should not check for duplicate notification when reminder is already sent")
    void test_23() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        verify(notificationRepository, times(1))
                .existsByReminderIdAndUserId(REMINDER_ID, USER_ID);

        verify(notificationRepository, times(1))
                .save(any(Notification.class));
    }

    @Test
    @DisplayName("Should associate notification with the exact reminder being processed")
    void test_24() {

        when(taskReminderRepository.findByIdForUpdate(REMINDER_ID))
                .thenReturn(Optional.of(reminder));

        when(notificationRepository.existsByReminderIdAndUserId(
                REMINDER_ID, USER_ID
        )).thenReturn(false);

        taskReminderProcessingService.processReminder(REMINDER_ID);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        Notification notification = captor.getValue();

        assertEquals(reminder, notification.getReminder());
        assertEquals(REMINDER_ID, notification.getReminder().getId());
        assertEquals(USER_ID, notification.getUser().getId());
    }
}