package com.fluxora.service;


import com.fluxora.dto.response.NotificationResponse;
import com.fluxora.entity.Notification;
import com.fluxora.entity.Task;
import com.fluxora.entity.User;
import com.fluxora.enums.NotificationFilter;
import com.fluxora.repository.NotificationRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            TaskRepository taskRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> findAll(
            NotificationFilter filter,
            Pageable pageable,
            String email
    ) {
        User user = findUser(email);

        if (filter == null) {
            filter = NotificationFilter.ALL;
        }

        Page<Notification> notifications = switch (filter) {
            case ALL -> notificationRepository
                    .findByUserIdOrderByCreatedAtDescIdDesc(user.getId(), pageable);

            case UNREAD -> notificationRepository
                    .findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(user.getId(), pageable);

            case READ -> notificationRepository
                    .findByUserIdAndReadAtIsNotNullOrderByCreatedAtDescIdDesc(user.getId(), pageable);
        };

        return notifications.map(this::toResponse);
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId, String email) {
        User user = findUser(email);

        Notification notification = notificationRepository
                .findByIdAndUserId(notificationId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        notification.markAsRead(Instant.now());

        return toResponse(notification);
    }

    @Transactional
    public int markAllAsRead(String email) {
        User user = findUser(email);

        return notificationRepository.markAllAsRead(user.getId(), Instant.now());
    }

    @Transactional(readOnly = true)
    public long countUnread(String email) {
        User user = findUser(email);

        return notificationRepository.countByUserIdAndReadAtIsNull(user.getId());
    }

    @Transactional
    public void delete(Long notificationId, String email) {
        User user = findUser(email);

        int deleted = notificationRepository.deleteByIdAndUserId(notificationId, user.getId());

        if (deleted == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Notification not found"
            );
        }
    }

    @Transactional
    public int deleteAll(String email) {
        User user = findUser(email);

        return notificationRepository.deleteAllByUserId(user.getId());
    }

    @Transactional
    public void notifyTaskUnblocked(Task task) {
        if (task.getAssignee() == null) {
            return;
        }

        Notification notification = new Notification(
                task.getAssignee(),
                task.getId(),
                "Task unlocked",
                "Your task is unlocked and ready to be started"
        );

        notificationRepository.save(notification);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private NotificationResponse toResponse(Notification notification) {
        boolean taskAvailable = taskRepository.existsById(notification.getTaskId());

        return new NotificationResponse(
                notification.getId(),
                notification.getTaskId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getCreatedAt(),
                notification.getReadAt(),
                notification.isRead(),
                taskAvailable
        );
    }
}
