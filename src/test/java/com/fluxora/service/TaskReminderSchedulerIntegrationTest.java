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
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = {
        "fluxora.reminders.scheduler-cron=-"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskReminderSchedulerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TaskReminderScheduler scheduler;

    @Autowired
    private TaskReminderRepository taskReminderRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private TaskReminderProcessingService processingService;

    private TransactionTemplate transactionTemplate;

    private Long userId;
    private Long projectId;

    @BeforeEach
    void setUp() {

        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.execute(status -> {

            User owner = new User(
                    "Owner",
                    "owner-" + UUID.randomUUID() + "@example.com",
                    "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
            );

            entityManager.persist(owner);

            Project project = new Project(
                    "Test Project",
                    "Integration test project"
            );

            project.assignTo(owner);

            entityManager.persist(project);

            entityManager.flush();

            userId = owner.getId();
            projectId = project.getId();

            return null;
        });
    }

    private Long createReminder(String title, Instant sendAt) {

        return transactionTemplate.execute(status -> {

            User owner = entityManager.find(User.class, userId);
            Project project = entityManager.find(Project.class, projectId);

            Task task = new Task(
                    title,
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

            TaskReminder reminder = new TaskReminder(
                    task,
                    owner,
                    TaskReminderType.ONE_DAY,
                    sendAt
            );

            entityManager.persist(reminder);

            entityManager.flush();

            return reminder.getId();
        });
    }

    private TaskReminder findReminder(Long reminderId) {

        return transactionTemplate.execute(status ->
                taskReminderRepository.findById(reminderId).orElseThrow()
        );
    }

    private long countNotifications() {

        return transactionTemplate.execute(status ->
                notificationRepository.countByUserIdAndReadAtIsNull(userId)
        );
    }

    @Test
    @DisplayName("Should fetch and process due reminders")
    void test_01() {

        Long reminderId = createReminder(
                "Due Task",
                Instant.now().minusSeconds(60)
        );

        scheduler.processDueReminders();

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder(reminderId).getStatus()
        );

        assertEquals(1, countNotifications());
    }

    @Test
    @DisplayName("Should process multiple due reminders in the same execution")
    void test_02() {

        Long firstReminderId = createReminder(
                "First Task",
                Instant.now().minusSeconds(120)
        );

        Long secondReminderId = createReminder(
                "Second Task",
                Instant.now().minusSeconds(60)
        );

        scheduler.processDueReminders();

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder(firstReminderId).getStatus()
        );

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder(secondReminderId).getStatus()
        );

        assertEquals(2, countNotifications());
    }

    @Test
    @DisplayName("Should continue processing other reminders when one fails")
    void test_03() {

        Long failingReminderId = createReminder(
                "Failing Task",
                Instant.now().minusSeconds(120)
        );

        Long successfulReminderId = createReminder(
                "Successful Task",
                Instant.now().minusSeconds(60)
        );

        doThrow(new IllegalStateException("Simulated processing failure"))
                .when(processingService)
                .processReminder(failingReminderId);

        assertDoesNotThrow(() ->
                scheduler.processDueReminders()
        );

        assertEquals(
                TaskReminderStatus.PENDING,
                findReminder(failingReminderId).getStatus()
        );

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder(successfulReminderId).getStatus()
        );

        assertEquals(1, countNotifications());
    }

    @Test
    @DisplayName("Should not process reminders scheduled for the future")
    void test_04() {

        Long reminderId = createReminder(
                "Future Task",
                Instant.now().plusSeconds(3600)
        );

        scheduler.processDueReminders();

        assertEquals(
                TaskReminderStatus.PENDING,
                findReminder(reminderId).getStatus()
        );

        assertEquals(0, countNotifications());
    }

    @Test
    @DisplayName("Should not create duplicate notifications when scheduler runs repeatedly")
    void test_05() {

        Long reminderId = createReminder(
                "Repeated Task",
                Instant.now().minusSeconds(60)
        );

        scheduler.processDueReminders();

        scheduler.processDueReminders();

        assertEquals(
                TaskReminderStatus.SENT,
                findReminder(reminderId).getStatus()
        );

        assertEquals(1, countNotifications());
    }

    @Test
    @DisplayName("Should process reminders overdue after system downtime")
    void test_06() {

        Long reminderId = createReminder(
                "Overdue Task",
                Instant.now().minusSeconds(86400)
        );

        scheduler.processDueReminders();

        TaskReminder persistedReminder = findReminder(reminderId);

        assertEquals(
                TaskReminderStatus.SENT,
                persistedReminder.getStatus()
        );

        assertNotNull(persistedReminder.getSentAt());

        assertEquals(1, countNotifications());
    }
}