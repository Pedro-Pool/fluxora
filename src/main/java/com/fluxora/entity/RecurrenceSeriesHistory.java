package com.fluxora.entity;


import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recurrence_series_history")
public class RecurrenceSeriesHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recurrence_series_id", nullable = false)
    private RecurrenceSeries recurrenceSeries;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "field_name", nullable = false, length = 100)
    private String fieldName;

    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected RecurrenceSeriesHistory(){}

    public RecurrenceSeriesHistory(RecurrenceSeries recurrenceSeries,
                                   Project project,
                                   User user,
                                   String fieldName,
                                   String oldValue,
                                   String newValue) {

        if (recurrenceSeries == null) {
            throw new IllegalArgumentException("Recurrence series cannot be null");
        }
        if (project == null) {
            throw new IllegalArgumentException("Project cannot be null");
        }
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null");
        }
        if (fieldName == null || fieldName.isBlank()) {
            throw new IllegalArgumentException("Field name cannot be blank");
        }

        this.recurrenceSeries = recurrenceSeries;
        this.project = project;
        this.user = user;
        this.fieldName = fieldName;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public RecurrenceSeries getRecurrenceSeries() {
        return recurrenceSeries;
    }

    public Project getProject() {
        return project;
    }

    public User getUser() {
        return user;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
