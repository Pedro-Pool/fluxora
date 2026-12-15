package com.fluxora.repository;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskReminderIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TaskReminderRepository taskReminderRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User anotherUser;
    private Project project;
    private Task task;

    @BeforeEach
    void setUp() {
        owner = new User(
                "Owner",
                "owner@example.com",
                "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
        );

        anotherUser = new User(
                "Another User",
                "another@example.com",
                "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
        );

        entityManager.persist(owner);
        entityManager.persist(anotherUser);

        project = new Project("Test Project", "Integration test project");
        project.assignTo(owner);

        entityManager.persist(project);

        task = createTask();

        entityManager.flush();
    }

    private Task createTask() {
        Task task = new Task("Integration Test Task", "Task description");

        task.assignTo(project);
        task.setCreatedBy(owner);

        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now().plusDays(2),
                null
        );

        entityManager.persist(task);
        entityManager.flush();

        return task;
    }

    private TaskReminder createReminder(
            Task task,
            TaskReminderType type,
            Instant sendAt
    ) {
        return new TaskReminder(task, owner, type, sendAt);
    }

    private Notification createNotification(
            TaskReminder reminder,
            User user
    ) {
        return new Notification(
                reminder,
                user,
                task.getId(),
                "Task reminder",
                "Your task is approaching its due date"
        );
    }

    @Test
    @DisplayName("Should persist task reminder")
    void test_01() {
        Instant sendAt = Instant.now().plusSeconds(3600)
                .truncatedTo(ChronoUnit.MICROS);

        TaskReminder reminder = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                sendAt
        );

        TaskReminder saved = taskReminderRepository.saveAndFlush(reminder);

        entityManager.clear();

        TaskReminder found = taskReminderRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getId()).isNotNull();
        assertThat(found.getTask().getId()).isEqualTo(task.getId());
        assertThat(found.getUser().getId()).isEqualTo(owner.getId());
        assertThat(found.getReminderType()).isEqualTo(TaskReminderType.ONE_HOUR);
        assertThat(found.getSendAt()).isEqualTo(sendAt);
        assertThat(found.getStatus()).isEqualTo(TaskReminderStatus.PENDING);
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should find reminders by task id")
    void test_02() {
        TaskReminder first = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        TaskReminder second = createReminder(
                task,
                TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(86400)
        );

        taskReminderRepository.saveAllAndFlush(List.of(first, second));

        List<TaskReminder> result =
                taskReminderRepository.findByTaskId(task.getId());

        assertThat(result)
                .hasSize(2)
                .extracting(TaskReminder::getReminderType)
                .containsExactlyInAnyOrder(
                        TaskReminderType.ONE_HOUR,
                        TaskReminderType.ONE_DAY
                );
    }

    @Test
    @DisplayName("Should find reminders by task id and status")
    void test_03() {
        TaskReminder pending = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        TaskReminder canceled = createReminder(
                task,
                TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(86400)
        );

        canceled.cancel();

        taskReminderRepository.saveAllAndFlush(
                List.of(pending, canceled)
        );

        List<TaskReminder> result =
                taskReminderRepository.findByTaskIdAndStatus(
                        task.getId(),
                        TaskReminderStatus.PENDING
                );

        assertThat(result)
                .hasSize(1)
                .extracting(TaskReminder::getReminderType)
                .containsExactly(TaskReminderType.ONE_HOUR);
    }

    @Test
    @DisplayName("Should find active reminder by task id and reminder type")
    void test_04() {
        TaskReminder reminder = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        taskReminderRepository.saveAndFlush(reminder);

        var result = taskReminderRepository
                .findByTaskIdAndReminderTypeAndStatusNot(
                        task.getId(),
                        TaskReminderType.ONE_HOUR,
                        TaskReminderStatus.CANCELED
                );

        assertThat(result).isPresent();
        assertThat(result.get().getReminderType())
                .isEqualTo(TaskReminderType.ONE_HOUR);
    }

    @Test
    @DisplayName("Should find only due pending reminders")
    void test_05() {
        Instant now = Instant.now();

        TaskReminder overdue = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                now.minusSeconds(3600)
        );

        TaskReminder future = createReminder(
                task,
                TaskReminderType.ONE_DAY,
                now.plusSeconds(86400)
        );

        TaskReminder canceled = createReminder(
                task,
                TaskReminderType.THIRTY_MINUTES,
                now.minusSeconds(1800)
        );

        canceled.cancel();

        taskReminderRepository.saveAllAndFlush(
                List.of(overdue, future, canceled)
        );

        List<TaskReminder> result =
                taskReminderRepository.findDueReminders(
                        TaskReminderStatus.PENDING,
                        now
                );

        assertThat(result)
                .hasSize(1)
                .extracting(TaskReminder::getReminderType)
                .containsExactly(TaskReminderType.ONE_HOUR);
    }

    @Test
    @DisplayName("Should order due reminders chronologically")
    void test_06() {
        Instant now = Instant.now();

        TaskReminder later = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                now.minusSeconds(1800)
        );

        TaskReminder earlier = createReminder(
                task,
                TaskReminderType.ONE_DAY,
                now.minusSeconds(3600)
        );

        TaskReminder last = createReminder(
                task,
                TaskReminderType.TWO_HOURS,
                now.minusSeconds(900)
        );

        taskReminderRepository.saveAllAndFlush(
                List.of(later, earlier, last)
        );

        List<TaskReminder> result =
                taskReminderRepository.findDueReminders(
                        TaskReminderStatus.PENDING,
                        now
                );

        assertThat(result)
                .extracting(TaskReminder::getReminderType)
                .containsExactly(
                        TaskReminderType.ONE_DAY,
                        TaskReminderType.ONE_HOUR,
                        TaskReminderType.TWO_HOURS
                );
    }

    @Test
    @DisplayName("Should prevent duplicate active reminders of the same type")
    void test_07() {
        TaskReminder first = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        taskReminderRepository.saveAndFlush(first);

        TaskReminder duplicate = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(7200)
        );

        assertThatThrownBy(
                () -> taskReminderRepository.saveAndFlush(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should allow a new reminder after previous reminder is canceled")
    void test_08() {
        TaskReminder canceled = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        canceled.cancel();

        taskReminderRepository.saveAndFlush(canceled);

        TaskReminder replacement = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(7200)
        );

        taskReminderRepository.saveAndFlush(replacement);

        var result = taskReminderRepository
                .findByTaskIdAndReminderTypeAndStatusNot(
                        task.getId(),
                        TaskReminderType.ONE_HOUR,
                        TaskReminderStatus.CANCELED
                );

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(replacement.getId());
        assertThat(result.get().getStatus())
                .isEqualTo(TaskReminderStatus.PENDING);
    }

    @Test
    @DisplayName("Should persist notification and maintain reminder relationship")
    void test_09() {
        TaskReminder reminder = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        taskReminderRepository.saveAndFlush(reminder);

        Notification notification = createNotification(reminder, owner);

        Notification saved =
                notificationRepository.saveAndFlush(notification);

        entityManager.clear();

        Notification found = notificationRepository
                .findByIdAndUserId(saved.getId(), owner.getId())
                .orElseThrow();

        assertThat(found.getId()).isNotNull();
        assertThat(found.getReminder().getId()).isEqualTo(reminder.getId());
        assertThat(found.getUser().getId()).isEqualTo(owner.getId());
        assertThat(found.getTaskId()).isEqualTo(task.getId());
        assertThat(found.getTitle()).isEqualTo("Task reminder");
        assertThat(found.getMessage())
                .isEqualTo("Your task is approaching its due date");
        assertThat(found.getReadAt()).isNull();

        assertThat(
                notificationRepository.existsByReminderIdAndUserId(
                        reminder.getId(),
                        owner.getId()
                )
        ).isTrue();
    }

    @Test
    @DisplayName("Should filter notifications by read status and mark all as read")
    void test_10() {
        TaskReminder firstReminder = createReminder(
                task,
                TaskReminderType.ONE_HOUR,
                Instant.now().plusSeconds(3600)
        );

        TaskReminder secondReminder = createReminder(
                task,
                TaskReminderType.ONE_DAY,
                Instant.now().plusSeconds(86400)
        );

        taskReminderRepository.saveAllAndFlush(
                List.of(firstReminder, secondReminder)
        );

        Notification unread = createNotification(firstReminder, owner);

        Notification read = createNotification(secondReminder, owner);
        read.markAsRead(Instant.now());

        notificationRepository.saveAllAndFlush(
                List.of(unread, read)
        );

        var all = notificationRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(
                        owner.getId(),
                        PageRequest.of(0, 10)
                );

        var unreadNotifications = notificationRepository
                .findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
                        owner.getId(),
                        PageRequest.of(0, 10)
                );

        var readNotifications = notificationRepository
                .findByUserIdAndReadAtIsNotNullOrderByCreatedAtDescIdDesc(
                        owner.getId(),
                        PageRequest.of(0, 10)
                );

        assertThat(all.getTotalElements()).isEqualTo(2);
        assertThat(unreadNotifications.getTotalElements()).isEqualTo(1);
        assertThat(readNotifications.getTotalElements()).isEqualTo(1);
        assertThat(
                notificationRepository.countByUserIdAndReadAtIsNull(
                        owner.getId()
                )
        ).isEqualTo(1);

        int updated = notificationRepository.markAllAsRead(
                owner.getId(),
                Instant.now()
        );

        entityManager.flush();
        entityManager.clear();

        assertThat(updated).isEqualTo(1);

        assertThat(
                notificationRepository.countByUserIdAndReadAtIsNull(
                        owner.getId()
                )
        ).isZero();
    }
}