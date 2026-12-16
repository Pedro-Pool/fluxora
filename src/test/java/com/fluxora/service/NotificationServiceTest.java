package com.fluxora.service;

import com.fluxora.dto.response.NotificationResponse;
import com.fluxora.entity.*;
import com.fluxora.enums.NotificationFilter;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.repository.NotificationRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long TASK_ID = 10L;
    private static final Long NOTIFICATION_ID = 100L;
    private static final String EMAIL = "user@email.com";

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User user;
    private User otherUser;
    private Task task;
    private TaskReminder reminder;
    private Notification notification;

    private Pageable pageable;

    @BeforeEach
    void setUp() {
        user = new User("Test User", EMAIL, "password-hash");
        ReflectionTestUtils.setField(user, "id", USER_ID);

        otherUser = new User("Other User", "other@email.com", "password-hash");
        ReflectionTestUtils.setField(otherUser, "id", OTHER_USER_ID);

        task = new Task("Test Task", "Task description");
        ReflectionTestUtils.setField(task, "id", TASK_ID);

        task.assignTo(user);

        reminder = new TaskReminder(
                task,
                user,
                TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(3600)
        );

        notification = new Notification(
                reminder,
                user,
                TASK_ID,
                "Task reminder",
                "Your task is approaching its due date"
        );

        ReflectionTestUtils.setField(notification, "id", NOTIFICATION_ID);

        pageable = PageRequest.of(0, 10);

        lenient().when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        lenient().when(taskRepository.existsById(TASK_ID))
                .thenReturn(true);
    }

    @Test
    @DisplayName("Should list all notifications when filter is null")
    void test_01() {
        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                USER_ID, pageable
        )).thenReturn(page);

        Page<NotificationResponse> result = notificationService.findAll(
                null, pageable, EMAIL
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(NOTIFICATION_ID, result.getContent().getFirst().id());
        assertTrue(result.getContent().getFirst().taskAvailable());

        verify(notificationRepository).findByUserIdOrderByCreatedAtDescIdDesc(
                USER_ID, pageable
        );
    }

    @Test
    @DisplayName("Should list all notifications when filter is ALL")
    void test_02() {
        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                USER_ID, pageable
        )).thenReturn(page);

        Page<NotificationResponse> result = notificationService.findAll(
                NotificationFilter.ALL, pageable, EMAIL
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(TASK_ID, result.getContent().getFirst().taskId());
    }

    @Test
    @DisplayName("Should list only unread notifications")
    void test_03() {
        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository
                .findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
                        USER_ID, pageable
                )).thenReturn(page);

        Page<NotificationResponse> result = notificationService.findAll(
                NotificationFilter.UNREAD, pageable, EMAIL
        );

        assertEquals(1, result.getTotalElements());
        assertFalse(result.getContent().getFirst().read());

        verify(notificationRepository)
                .findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
                        USER_ID, pageable
                );
    }

    @Test
    @DisplayName("Should list only read notifications")
    void test_04() {
        notification.markAsRead(Instant.now());

        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository
                .findByUserIdAndReadAtIsNotNullOrderByCreatedAtDescIdDesc(
                        USER_ID, pageable
                )).thenReturn(page);

        Page<NotificationResponse> result = notificationService.findAll(
                NotificationFilter.READ, pageable, EMAIL
        );

        assertEquals(1, result.getTotalElements());
        assertTrue(result.getContent().getFirst().read());
    }

    @Test
    @DisplayName("Should return empty page when user has no notifications")
    void test_05() {
        when(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                USER_ID, pageable
        )).thenReturn(Page.empty(pageable));

        Page<NotificationResponse> result = notificationService.findAll(
                NotificationFilter.ALL, pageable, EMAIL
        );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    @DisplayName("Should indicate when associated task is unavailable")
    void test_06() {
        when(taskRepository.existsById(TASK_ID)).thenReturn(false);

        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(
                USER_ID, pageable
        )).thenReturn(page);

        Page<NotificationResponse> result = notificationService.findAll(
                NotificationFilter.ALL, pageable, EMAIL
        );

        assertFalse(result.getContent().getFirst().taskAvailable());
    }

    @Test
    @DisplayName("Should mark notification as read")
    void test_07() {
        when(notificationRepository.findByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(Optional.of(notification));

        NotificationResponse result = notificationService.markAsRead(
                NOTIFICATION_ID, EMAIL
        );

        assertTrue(result.read());
        assertNotNull(result.readAt());
    }

    @Test
    @DisplayName("Should preserve original read date when notification is already read")
    void test_08() {
        Instant originalReadAt = Instant.now().minusSeconds(3600);
        notification.markAsRead(originalReadAt);

        when(notificationRepository.findByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(Optional.of(notification));

        NotificationResponse result = notificationService.markAsRead(
                NOTIFICATION_ID, EMAIL
        );

        assertTrue(result.read());
        assertEquals(originalReadAt, result.readAt());
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when notification does not exist")
    void test_09() {
        when(notificationRepository.findByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead(NOTIFICATION_ID, EMAIL)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should not allow marking another user's notification as read")
    void test_10() {
        when(notificationRepository.findByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead(NOTIFICATION_ID, EMAIL)
        );

        assertNull(notification.getReadAt());
    }

    @Test
    @DisplayName("Should mark all unread notifications as read")
    void test_11() {
        when(notificationRepository.markAllAsRead(
                eq(USER_ID), any(Instant.class)
        )).thenReturn(5);

        int result = notificationService.markAllAsRead(EMAIL);

        assertEquals(5, result);
    }

    @Test
    @DisplayName("Should return zero when there are no unread notifications")
    void test_12() {
        when(notificationRepository.markAllAsRead(
                eq(USER_ID), any(Instant.class)
        )).thenReturn(0);

        int result = notificationService.markAllAsRead(EMAIL);

        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should mark all notifications only for authenticated user")
    void test_13() {
        when(notificationRepository.markAllAsRead(
                eq(USER_ID), any(Instant.class)
        )).thenReturn(3);

        notificationService.markAllAsRead(EMAIL);

        verify(notificationRepository).markAllAsRead(
                eq(USER_ID), any(Instant.class)
        );

        verify(notificationRepository, never()).markAllAsRead(
                eq(OTHER_USER_ID), any(Instant.class)
        );
    }

    @Test
    @DisplayName("Should count unread notifications")
    void test_14() {
        when(notificationRepository.countByUserIdAndReadAtIsNull(USER_ID))
                .thenReturn(7L);

        long result = notificationService.countUnread(EMAIL);

        assertEquals(7L, result);
    }

    @Test
    @DisplayName("Should return zero when there are no unread notifications")
    void test_15() {
        when(notificationRepository.countByUserIdAndReadAtIsNull(USER_ID))
                .thenReturn(0L);

        long result = notificationService.countUnread(EMAIL);

        assertEquals(0L, result);
    }

    @Test
    @DisplayName("Should delete notification belonging to authenticated user")
    void test_16() {
        when(notificationRepository.deleteByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(1);

        assertDoesNotThrow(
                () -> notificationService.delete(NOTIFICATION_ID, EMAIL)
        );

        verify(notificationRepository).deleteByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        );
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when notification cannot be deleted")
    void test_17() {
        when(notificationRepository.deleteByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(0);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.delete(NOTIFICATION_ID, EMAIL)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should not delete another user's notification")
    void test_18() {
        when(notificationRepository.deleteByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        )).thenReturn(0);

        assertThrows(
                ResponseStatusException.class,
                () -> notificationService.delete(NOTIFICATION_ID, EMAIL)
        );

        verify(notificationRepository).deleteByIdAndUserId(
                NOTIFICATION_ID, USER_ID
        );

        verify(notificationRepository, never()).deleteByIdAndUserId(
                NOTIFICATION_ID, OTHER_USER_ID
        );
    }

    @Test
    @DisplayName("Should delete all notifications belonging to authenticated user")
    void test_19() {
        when(notificationRepository.deleteAllByUserId(USER_ID))
                .thenReturn(5);

        int result = notificationService.deleteAll(EMAIL);

        assertEquals(5, result);
    }

    @Test
    @DisplayName("Should return zero when user has no notifications to delete")
    void test_20() {
        when(notificationRepository.deleteAllByUserId(USER_ID))
                .thenReturn(0);

        int result = notificationService.deleteAll(EMAIL);

        assertEquals(0, result);
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when user does not exist while listing notifications")
    void test_21() {
        when(userRepository.findByEmail("unknown@email.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.findAll(
                        NotificationFilter.ALL,
                        pageable,
                        "unknown@email.com"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when user does not exist while marking notification as read")
    void test_22() {
        when(userRepository.findByEmail("unknown@email.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead(
                        NOTIFICATION_ID,
                        "unknown@email.com"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when user does not exist while marking all as read")
    void test_23() {
        when(userRepository.findByEmail("unknown@email.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAllAsRead("unknown@email.com")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when user does not exist while counting unread notifications")
    void test_24() {
        when(userRepository.findByEmail("unknown@email.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.countUnread("unknown@email.com")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    @DisplayName("Should create notification without reminder")
    void test_25() {
        Notification unblockNotification = new Notification(
                user,
                TASK_ID,
                "Task unlocked",
                "Your task is unlocked and ready to be started"
        );

        assertNull(unblockNotification.getReminder());
        assertEquals(user, unblockNotification.getUser());
        assertEquals(TASK_ID, unblockNotification.getTaskId());
        assertNotNull(unblockNotification.getCreatedAt());
    }

    @Test
    @DisplayName("Should create reminder notification with associated reminder")
    void test_26() {
        Notification reminderNotification = new Notification(
                reminder,
                user,
                TASK_ID,
                "Task reminder",
                "Your task is approaching its due date"
        );

        assertNotNull(reminderNotification.getReminder());
        assertEquals(reminder, reminderNotification.getReminder());
        assertEquals(user, reminderNotification.getUser());
    }

    @Test
    @DisplayName("Should create unblock notification for task assignee")
    void test_27() {
        notificationService.notifyTaskUnblocked(task);

        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        Notification saved = captor.getValue();

        assertNull(saved.getReminder());
        assertEquals(user, saved.getUser());
        assertEquals(TASK_ID, saved.getTaskId());
        assertEquals("Task unlocked", saved.getTitle());
        assertEquals(
                "Your task is unlocked and ready to be started",
                saved.getMessage()
        );
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    @DisplayName("Should not create unblock notification when task has no assignee")
    void test_28() {
        task.assignTo((User) null);

        notificationService.notifyTaskUnblocked(task);

        verify(notificationRepository, never()).save(any(Notification.class));
    }
}