package com.fluxora.service;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskReminderType;
import com.fluxora.enums.TaskStatus;
import com.fluxora.enums.NotificationFilter;
import com.fluxora.repository.NotificationRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "fluxora.reminders.scheduler-cron=-"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class NotificationSecurityIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private User owner;
    private User anotherUser;

    private Long ownerId;
    private Long anotherUserId;

    private String ownerEmail;
    private String anotherUserEmail;

    @BeforeEach
    void setUp() {

        transactionTemplate = new TransactionTemplate(transactionManager);

        transactionTemplate.execute(status -> {

            ownerEmail = "owner-" + UUID.randomUUID() + "@example.com";
            anotherUserEmail = "another-" + UUID.randomUUID() + "@example.com";

            owner = new User(
                    "Owner",
                    ownerEmail,
                    "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
            );

            anotherUser = new User(
                    "Another User",
                    anotherUserEmail,
                    "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
            );

            entityManager.persist(owner);
            entityManager.persist(anotherUser);

            entityManager.flush();

            ownerId = owner.getId();
            anotherUserId = anotherUser.getId();

            return null;
        });
    }

    private Long createNotification(Long userId, String title, boolean read) {

        return transactionTemplate.execute(status -> {

            User user = entityManager.find(User.class, userId);

            Project project = new Project(
                    "Project " + UUID.randomUUID(),
                    "Notification security test"
            );

            project.assignTo(user);

            entityManager.persist(project);

            Task task = new Task(
                    title,
                    "Task description"
            );

            task.assignTo(project);
            task.setCreatedBy(user);

            task.updatePlanning(
                    TaskStatus.TODO,
                    TaskPriority.MEDIUM,
                    LocalDate.now().plusDays(2),
                    null
            );

            entityManager.persist(task);

            TaskReminder reminder = new TaskReminder(
                    task,
                    user,
                    TaskReminderType.ONE_DAY,
                    Instant.now().plusSeconds(3600)
            );

            entityManager.persist(reminder);

            Notification notification = new Notification(
                    reminder,
                    user,
                    task.getId(),
                    "Task reminder",
                    "Your task \"" + title + "\" is due"
            );

            if (read) {
                notification.markAsRead(Instant.now());
            }

            entityManager.persist(notification);
            entityManager.flush();

            return notification.getId();
        });
    }

    private Notification findNotification(Long notificationId, Long userId) {

        return transactionTemplate.execute(status ->
                notificationRepository
                        .findByIdAndUserId(notificationId, userId)
                        .orElseThrow()
        );
    }

    @Test
    @DisplayName("Should list only notifications belonging to authenticated user")
    void test_01() {

        Long ownerNotificationId = createNotification(
                ownerId,
                "Owner Task",
                false
        );

        createNotification(
                anotherUserId,
                "Another User Task",
                false
        );

        var result = notificationService.findAll(
                NotificationFilter.ALL,
                PageRequest.of(0, 10),
                ownerEmail
        );

        assertEquals(1, result.getTotalElements());

        assertTrue(
                notificationRepository
                        .findByIdAndUserId(ownerNotificationId, ownerId)
                        .isPresent()
        );
    }

    @Test
    @DisplayName("Should not allow user to mark another user's notification as read")
    void test_02() {

        Long notificationId = createNotification(
                anotherUserId,
                "Another User Task",
                false
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead(
                        notificationId,
                        ownerEmail
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        assertNull(
                findNotification(notificationId, anotherUserId).getReadAt()
        );
    }

    @Test
    @DisplayName("Should allow user to mark their own notification as read")
    void test_03() {

        Long notificationId = createNotification(
                ownerId,
                "Owner Task",
                false
        );

        notificationService.markAsRead(
                notificationId,
                ownerEmail
        );

        assertNotNull(
                findNotification(notificationId, ownerId).getReadAt()
        );
    }

    @Test
    @DisplayName("Should not allow user to delete another user's notification")
    void test_04() {

        Long notificationId = createNotification(
                anotherUserId,
                "Another User Task",
                false
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.delete(
                        notificationId,
                        ownerEmail
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        assertTrue(
                notificationRepository.existsById(notificationId)
        );
    }

    @Test
    @DisplayName("Should allow user to delete their own notification")
    void test_05() {

        Long notificationId = createNotification(
                ownerId,
                "Owner Task",
                false
        );

        notificationService.delete(
                notificationId,
                ownerEmail
        );

        assertFalse(
                notificationRepository.existsById(notificationId)
        );
    }

    @Test
    @DisplayName("Should count unread notifications only for authenticated user")
    void test_06() {

        createNotification(ownerId, "Owner Unread", false);
        createNotification(ownerId, "Owner Read", true);

        createNotification(anotherUserId, "Another Unread", false);
        createNotification(anotherUserId, "Another Unread 2", false);

        assertEquals(
                1,
                notificationService.countUnread(ownerEmail)
        );

        assertEquals(
                2,
                notificationService.countUnread(anotherUserEmail)
        );
    }

    @Test
    @DisplayName("Should mark all as read only for authenticated user")
    void test_07() {

        Long ownerNotificationId1 = createNotification(
                ownerId,
                "Owner Task 1",
                false
        );

        Long ownerNotificationId2 = createNotification(
                ownerId,
                "Owner Task 2",
                false
        );

        Long anotherNotificationId = createNotification(
                anotherUserId,
                "Another User Task",
                false
        );

        int updated = notificationService.markAllAsRead(ownerEmail);

        assertEquals(2, updated);

        assertNotNull(
                findNotification(ownerNotificationId1, ownerId).getReadAt()
        );

        assertNotNull(
                findNotification(ownerNotificationId2, ownerId).getReadAt()
        );

        assertNull(
                findNotification(anotherNotificationId, anotherUserId).getReadAt()
        );
    }

    @Test
    @DisplayName("Should delete all notifications only for authenticated user")
    void test_08() {

        Long ownerNotificationId1 = createNotification(
                ownerId,
                "Owner Task 1",
                false
        );

        Long ownerNotificationId2 = createNotification(
                ownerId,
                "Owner Task 2",
                true
        );

        Long anotherNotificationId = createNotification(
                anotherUserId,
                "Another User Task",
                false
        );

        int deleted = notificationService.deleteAll(ownerEmail);

        assertEquals(2, deleted);

        assertFalse(
                notificationRepository.existsById(ownerNotificationId1)
        );

        assertFalse(
                notificationRepository.existsById(ownerNotificationId2)
        );

        assertTrue(
                notificationRepository.existsById(anotherNotificationId)
        );
    }
}