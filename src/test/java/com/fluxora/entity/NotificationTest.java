package com.fluxora.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class NotificationTest {

    private final Task task = new Task("Test task", "Description");

    private final User user = new User(
            "Test User",
            "test@email.com",
            "password-hash"
    );

    private final TaskReminder reminder = new TaskReminder(
            task,
            user,
            com.fluxora.enums.TaskReminderType.ONE_DAY,
            Instant.parse("2027-01-10T09:00:00Z")
    );

    @Test
    @DisplayName("Should create notification as unread")
    void test_01() {
        Notification notification = new Notification(
                reminder,
                user,
                1L,
                "Task reminder",
                "Your task is due tomorrow"
        );

        assertNotNull(notification.getCreatedAt());
        assertNull(notification.getReadAt());
        assertFalse(notification.isRead());
    }

    @Test
    @DisplayName("Should not create notification with null reminder")
    void test_02() {
        assertThrows(
                NullPointerException.class,
                () -> new Notification(
                        null, user, 1L, "Title", "Message"
                )
        );
    }

    @Test
    @DisplayName("Should not create notification with null user")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> new Notification(
                        reminder, null, 1L, "Title", "Message"
                )
        );
    }

    @Test
    @DisplayName("Should not create notification with null task ID")
    void test_04() {
        assertThrows(
                NullPointerException.class,
                () -> new Notification(
                        reminder, user, null, "Title", "Message"
                )
        );
    }

    @Test
    @DisplayName("Should not create notification with null title")
    void test_05() {
        assertThrows(
                NullPointerException.class,
                () -> new Notification(
                        reminder, user, 1L, null, "Message"
                )
        );
    }

    @Test
    @DisplayName("Should not create notification with null message")
    void test_06() {
        assertThrows(
                NullPointerException.class,
                () -> new Notification(
                        reminder, user, 1L, "Title", null
                )
        );
    }

    @Test
    @DisplayName("Should mark notification as read")
    void test_07() {
        Notification notification = new Notification(
                reminder,
                user,
                1L,
                "Task reminder",
                "Your task is due tomorrow"
        );

        Instant readAt = Instant.parse("2027-01-09T09:00:00Z");

        notification.markAsRead(readAt);

        assertTrue(notification.isRead());
        assertEquals(readAt, notification.getReadAt());
    }

    @Test
    @DisplayName("Should preserve original read date when marking notification as read again")
    void test_08() {
        Notification notification = new Notification(
                reminder,
                user,
                1L,
                "Task reminder",
                "Your task is due tomorrow"
        );

        Instant firstReadAt = Instant.parse("2027-01-09T09:00:00Z");
        Instant secondReadAt = Instant.parse("2027-01-09T10:00:00Z");

        notification.markAsRead(firstReadAt);
        notification.markAsRead(secondReadAt);

        assertTrue(notification.isRead());
        assertEquals(firstReadAt, notification.getReadAt());
    }
}