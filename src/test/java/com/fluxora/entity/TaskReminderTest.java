package com.fluxora.entity;

import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TaskReminderTest {

    private final Task task = new Task("Test task", "Description");

    private final User user = new User(
            "Test User",
            "test@email.com",
            "password-hash"
    );

    private final Instant sendAt =
            Instant.parse("2027-01-10T09:00:00Z");

    @Test
    @DisplayName("Should create reminder with PENDING status")
    void test_01() {
        TaskReminder reminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY, sendAt
        );

        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());
        assertSame(task, reminder.getTask());
        assertSame(user, reminder.getUser());
        assertEquals(TaskReminderType.ONE_DAY, reminder.getReminderType());
        assertEquals(sendAt, reminder.getSendAt());
        assertNotNull(reminder.getCreatedAt());
    }

    @Test
    @DisplayName("Should not create reminder with null task")
    void test_02() {
        assertThrows(
                NullPointerException.class,
                () -> new TaskReminder(
                        null, user, TaskReminderType.ONE_DAY, sendAt
                )
        );
    }

    @Test
    @DisplayName("Should not create reminder with null user")
    void test_03() {
        assertThrows(
                NullPointerException.class,
                () -> new TaskReminder(
                        task, null, TaskReminderType.ONE_DAY, sendAt
                )
        );
    }

    @Test
    @DisplayName("Should not create reminder with null reminder type")
    void test_04() {
        assertThrows(
                NullPointerException.class,
                () -> new TaskReminder(
                        task, user, null, sendAt
                )
        );
    }

    @Test
    @DisplayName("Should not create reminder with null send date")
    void test_05() {
        assertThrows(
                NullPointerException.class,
                () -> new TaskReminder(
                        task, user, TaskReminderType.ONE_DAY, null
                )
        );
    }

    @Test
    @DisplayName("Should update recipient of pending reminder")
    void test_06() {
        TaskReminder reminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY, sendAt
        );

        User newUser = new User(
                "New User",
                "new@email.com",
                "password-hash"
        );

        reminder.updatedRecipient(newUser);

        assertSame(newUser, reminder.getUser());
        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());
    }

    @Test
    @DisplayName("Should reschedule pending reminder")
    void test_07() {
        TaskReminder reminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY, sendAt
        );

        Instant newSendAt =
                Instant.parse("2027-01-11T09:00:00Z");

        reminder.reschedule(newSendAt);

        assertEquals(newSendAt, reminder.getSendAt());
        assertEquals(TaskReminderStatus.PENDING, reminder.getStatus());
    }

    @Test
    @DisplayName("Should mark reminder as sent and prevent further changes")
    void test_08() {
        TaskReminder reminder = new TaskReminder(
                task, user, TaskReminderType.ONE_DAY, sendAt
        );

        Instant sentAt =
                Instant.parse("2027-01-09T09:00:00Z");

        reminder.markAsSent(sentAt);

        assertEquals(TaskReminderStatus.SENT, reminder.getStatus());
        assertEquals(sendAt, reminder.getSendAt());
        assertEquals(sentAt, reminder.getSentAt());

        User newUser = new User(
                "New User",
                "new@email.com",
                "password-hash"
        );

        assertThrows(
                IllegalStateException.class,
                () -> reminder.updatedRecipient(newUser)
        );

        assertThrows(
                IllegalStateException.class,
                () -> reminder.reschedule(sendAt)
        );
    }
}
