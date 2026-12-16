package com.fluxora.entity;


import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "task_dependencies")
public class TaskDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "depends_on_task_id", nullable = false)
    private Task dependsOnTask;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected TaskDependency(){}

    public TaskDependency(Task task, Task dependsOnTask) {

        if (task == null || dependsOnTask == null) {
            throw new IllegalArgumentException("Both tasks are mandatory");
        }
        if (task.equals(dependsOnTask)) {
            throw new IllegalArgumentException("A task cannot depend on itself");
        }

        this.task = task;
        this.dependsOnTask = dependsOnTask;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Task getTask() {
        return task;
    }

    public Task getDependsOnTask() {
        return dependsOnTask;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
