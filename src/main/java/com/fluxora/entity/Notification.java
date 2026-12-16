package com.fluxora.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reminder_id")
    private TaskReminder reminder;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification(){}

    public Notification(TaskReminder reminder, User user, Long taskId, String title, String message) {
        this.reminder = Objects.requireNonNull(reminder);
        this.user = Objects.requireNonNull(user);
        this.taskId = Objects.requireNonNull(taskId);
        this.title = Objects.requireNonNull(title);
        this.message = Objects.requireNonNull(message);
        this.createdAt = Instant.now();
    }

    public Notification(User user, Long taskId, String title, String message) {
        this.reminder = null;
        this.user = Objects.requireNonNull(user);
        this.taskId = Objects.requireNonNull(taskId);
        this.title = Objects.requireNonNull(title);
        this.message = Objects.requireNonNull(message);
        this.createdAt = Instant.now();
    }

    public void markAsRead(Instant readAt) {
        if (this.readAt == null) {
            this.readAt = Objects.requireNonNull(readAt);
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    public Long getId() {
        return id;
    }

    public TaskReminder getReminder() {
        return reminder;
    }

    public User getUser() {
        return user;
    }

    public Long getTaskId() {
        return taskId;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
