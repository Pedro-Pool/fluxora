package com.fluxora.service;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskReminderStatus;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskStatus;
import com.fluxora.repository.NotificationRepository;
import com.fluxora.repository.TaskReminderRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskReminderProcessingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TaskReminderProcessingService processingService;

    @Autowired
    private TaskReminderRepository taskReminderRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private TaskReminderRepository taskReminderRepositorySpy;

    private User owner;
    private Project project;
    private Task task;
    private TaskReminder reminder;

    private Long reminderId;
    private Long userId;
    private Long taskId;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {

        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.execute(status -> {

            String uniqueEmail = "owner-" + UUID.randomUUID() + "@example.com";

            owner = new User(
                    "Owner",
                    uniqueEmail,
                    "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
            );

            entityManager.persist(owner);

            project = new Project(
                    "Test Project",
                    "Integration test project"
            );

            project.assignTo(owner);

            entityManager.persist(project);

            task = new Task(
                    "Integration Test Task",
                    "Task description"
            );

            task.assignTo(project);
            task.setCreatedBy(owner);

            task.updatePlanning(
                    TaskStatus.TODO,
                    TaskPriority.MEDIUM,
                    LocalDate.now().plusDays(2),
                    null
            );

            entityManager.persist(task);

            reminder = new TaskReminder(
                    task,
                    owner,
                    TaskReminderType.ONE_DAY,
                    Instant.now().minusSeconds(60)
            );

            entityManager.persist(reminder);

            entityManager.flush();

            userId = owner.getId();
            taskId = task.getId();
            reminderId = reminder.getId();

            return null;
        });
    }

    private <T> T executeInTransaction(Supplier<T> action) {

        return transactionTemplate.execute(status -> action.get());
    }

    private TaskReminder findReminder() {

        return executeInTransaction(() ->
                taskReminderRepository.findById(reminderId).orElseThrow()
        );
    }

    private List<Notification> findNotifications() {

        return executeInTransaction(() ->
                entityManager.createQuery("""
                        SELECT notification
                        FROM Notification notification
                        WHERE notification.reminder.id = :reminderId
                        """, Notification.class)
                        .setParameter("reminderId", reminderId)
                        .getResultList()
        );
    }

    @Test
    @DisplayName("Should create notification and mark reminder as sent")
    void test_01() {

        processingService.processReminder(reminderId);

        TaskReminder persistedReminder = findReminder();

        List<Notification> notifications = findNotifications();

        assertEquals(TaskReminderStatus.SENT, persistedReminder.getStatus());
        assertNotNull(persistedReminder.getSentAt());

        assertEquals(1, notifications.size());
    }

    @Test
    @DisplayName("Should persist notification with correct recipient and task information")
    void test_02() {

        processingService.processReminder(reminderId);

        List<Notification> notifications = findNotifications();

        assertEquals(1, notifications.size());

        Notification notification = notifications.get(0);

        assertEquals(userId, notification.getUser().getId());
        assertEquals(taskId, notification.getTaskId());

        assertEquals("Task reminder", notification.getTitle());

        assertEquals(
                "Your task \"Integration Test Task\" is due",
                notification.getMessage()
        );

        assertNotNull(notification.getCreatedAt());
        assertNull(notification.getReadAt());
    }

    @Test
    @DisplayName("Should not create duplicate notification when processing the same reminder twice")
    void test_03() {

        processingService.processReminder(reminderId);
        processingService.processReminder(reminderId);

        List<Notification> notifications = findNotifications();

        assertEquals(1, notifications.size());

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder().getStatus()
        );
    }

    @Test
    @DisplayName("Should not process reminder scheduled for the future")
    void test_04() {

        executeInTransaction(() -> {

            TaskReminder persistedReminder = taskReminderRepository
                    .findById(reminderId)
                    .orElseThrow();

            persistedReminder.reschedule(
                    Instant.now().plusSeconds(3600)
            );

            entityManager.flush();

            return null;
        });

        processingService.processReminder(reminderId);

        assertEquals(
                TaskReminderStatus.PENDING,
                findReminder().getStatus()
        );

        assertTrue(findNotifications().isEmpty());
    }

    @Test
    @DisplayName("Should not process reminder that was already sent")
    void test_05() {

        executeInTransaction(() -> {

            TaskReminder persistedReminder = taskReminderRepository
                    .findById(reminderId)
                    .orElseThrow();

            persistedReminder.markAsSent(Instant.now());

            entityManager.flush();

            return null;
        });

        processingService.processReminder(reminderId);

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder().getStatus()
        );

        assertTrue(findNotifications().isEmpty());
    }

    @Test
    @DisplayName("Should ignore nonexistent reminder")
    void test_06() {

        assertDoesNotThrow(() ->
                processingService.processReminder(Long.MAX_VALUE)
        );

        assertTrue(findNotifications().isEmpty());
    }

    @Test
    @DisplayName("Should process overdue reminder")
    void test_07() {

        executeInTransaction(() -> {

            TaskReminder persistedReminder = taskReminderRepository
                    .findById(reminderId)
                    .orElseThrow();

            persistedReminder.reschedule(
                    Instant.now().minusSeconds(86400)
            );

            entityManager.flush();

            return null;
        });

        processingService.processReminder(reminderId);

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder().getStatus()
        );

        assertEquals(1, findNotifications().size());
    }

    @Test
    @DisplayName("Should rollback notification creation when reminder processing fails")
    void test_08() {

        doAnswer(invocation -> {

            entityManager.flush();

            throw new IllegalStateException(
                    "Simulated database failure"
            );

        }).when(taskReminderRepositorySpy).save(any(TaskReminder.class));

        assertThrows(
                IllegalStateException.class,
                () -> processingService.processReminder(reminderId)
        );

        assertTrue(findNotifications().isEmpty());

        assertEquals(
                TaskReminderStatus.PENDING,
                findReminder().getStatus()
        );
    }
}