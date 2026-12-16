package com.fluxora.service;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.ProjectRole;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.repository.TaskDependencyRepository;
import com.fluxora.repository.TaskRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import java.util.concurrent.Callable;


import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest
class TaskDependencyConcurrencyTest extends AbstractIntegrationTest {
    @Autowired
    private TaskDependencyService taskDependencyService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskDependencyRepository taskDependencyRepository;

    @MockitoSpyBean
    private NotificationService notificationService;

    private TransactionTemplate transactionTemplate;

    private User owner;
    private Project project;

    private User createUser(String name, String email) {
        User user = new User(
                name,
                email,
                "$2a$10$abcdefghijklmnopqrstuu123456789012345678901234567890"
        );

        entityManager.persist(user);
        return user;
    }

    private Project createProject(String name, User user) {
        Project project = new Project(name, "Test project");
        project.assignTo(user);

        entityManager.persist(project);
        return project;
    }

    private void createProjectMember(
            Project project,
            User user,
            ProjectRole role
    ) {
        ProjectMember member = new ProjectMember(project, user, role);
        entityManager.persist(member);
    }

    private Task createTask(String title, TaskStatus status) {
        Task task = new Task(title, "Integration test task");
        task.assignTo(project);
        task.setCreatedBy(owner);
        task.updatePlanning(status, TaskPriority.MEDIUM, null, null);

        entityManager.persist(task);
        entityManager.flush();

        return task;
    }

    private <T> T executeInTransaction(Callable<T> action) {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        return transactionTemplate.execute(status -> {
            try {
                return action.call();
            } catch (RuntimeException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        });
    }
    private record TestData(
            Long ownerId,
            Long projectId,
            Long taskAId,
            Long taskBId,
            String email
    ) {}

    private TestData createTestData() {
        String email = "concurrency-" + UUID.randomUUID() + "@test.com";

        return executeInTransaction(() -> {
            User testOwner = createUser("Concurrency Owner", email);

            Project testProject = createProject(
                    "Concurrency Project",
                    testOwner
            );

            createProjectMember(
                    testProject,
                    testOwner,
                    ProjectRole.OWNER
            );

            this.project = testProject;
            this.owner = testOwner;

            Task taskA = createTask("Task A", TaskStatus.TODO);
            Task taskB = createTask("Task B", TaskStatus.TODO);

            entityManager.flush();

            return new TestData(
                    testOwner.getId(),
                    testProject.getId(),
                    taskA.getId(),
                    taskB.getId(),
                    email
            );
        });
    }
    private void createDependency(Task task, Task dependsOnTask) {
        TaskDependency dependency = new TaskDependency(task, dependsOnTask);
        entityManager.persist(dependency);
        entityManager.flush();
    }
    @Test
    @DisplayName("Should prevent circular dependencies created concurrently")
    void test_01() throws Exception {
        TestData data = createTestData();

        Long ownerId = data.ownerId();
        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        try {
            Future<?> first = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskDependencyService.addDependency(
                                data.email(),
                                project.getId(),
                                taskAId,
                                taskBId
                        );

                        successes.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        conflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            Future<?> second = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskDependencyService.addDependency(
                                data.email(),
                                data.projectId,
                                taskBId,
                                taskAId
                        );

                        successes.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        conflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);

            assertThat(successes.get()).isEqualTo(1);
            assertThat(conflicts.get()).isEqualTo(1);

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should prevent completing a task while a pending dependency is created concurrently")
    void test_02() throws Exception {
        TestData data = createTestData();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        try {
            Future<?> completeFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskService.complete(data.taskBId(), data.email());
                        successes.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        conflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            Future<?> dependencyFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskDependencyService.addDependency(
                                data.email(),
                                data.projectId(),
                                data.taskBId(),
                                data.taskAId()
                        );

                        successes.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        conflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            completeFuture.get(30, TimeUnit.SECONDS);
            dependencyFuture.get(30, TimeUnit.SECONDS);

            assertThat(successes.get()).isEqualTo(1);
            assertThat(conflicts.get()).isEqualTo(1);

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should send only one notification when concurrent removals unblock a task")
    void test_03() throws Exception {
        TestData data = createTestData();

        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        Long taskCId = executeInTransaction(() -> {
            Task taskA = entityManager.find(Task.class, taskAId);
            Task taskB = entityManager.find(Task.class, taskBId);
            User testOwner = entityManager.find(User.class, data.ownerId());

            Project testProject = entityManager.find(
                    Project.class,
                    taskA.getProject().getId()
            );

            taskA.assignTo(testOwner);

            Task taskC = new Task("Task C", "Integration test task");
            taskC.assignTo(testProject);
            taskC.setCreatedBy(testOwner);
            taskC.updatePlanning(
                    TaskStatus.TODO,
                    TaskPriority.MEDIUM,
                    null,
                    null
            );

            entityManager.persist(taskC);
            entityManager.flush();

            createDependency(taskA, taskB);
            createDependency(taskA, taskC);

            return taskC.getId();
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskDependencyService.removeDependency(
                            data.email(),
                            data.projectId(),
                            taskAId,
                            taskBId
                    );

                    return null;
                });

                return null;
            });

            Future<?> second = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskDependencyService.removeDependency(
                            data.email(),
                            data.projectId(),
                            taskAId,
                            taskCId
                    );

                    return null;
                });

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);

            verify(notificationService, times(1))
                    .notifyTaskUnblocked(any(Task.class));

            executeInTransaction(() -> {
                assertThat(taskDependencyRepository.findAllByTaskId(taskAId))
                        .isEmpty();

                Task taskA = taskRepository.findById(taskAId).orElseThrow();

                assertThat(taskA.getStatus()).isEqualTo(TaskStatus.TODO);

                return null;
            });

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should serialize dependency reopening and dependent task completion")
    void test_04() throws Exception {
        TestData data = createTestData();

        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        executeInTransaction(() -> {
            Task taskA = entityManager.find(Task.class, taskAId);
            Task taskB = entityManager.find(Task.class, taskBId);

            taskB.completed();

            createDependency(taskA, taskB);

            return null;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger completionSuccesses = new AtomicInteger();
        AtomicInteger completionConflicts = new AtomicInteger();
        AtomicInteger reopeningSuccesses = new AtomicInteger();

        try {
            Future<?> completeFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskService.complete(taskAId, data.email());
                        completionSuccesses.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        completionConflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            Future<?> reopenFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskService.update(
                            taskBId,
                            "Task B",
                            "Integration test task",
                            TaskStatus.IN_PROGRESS,
                            TaskPriority.MEDIUM,
                            null,
                            null,
                            null,
                            data.email()
                    );

                    reopeningSuccesses.incrementAndGet();

                    return null;
                });

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            completeFuture.get(30, TimeUnit.SECONDS);
            reopenFuture.get(30, TimeUnit.SECONDS);

            assertThat(reopeningSuccesses.get()).isEqualTo(1);

            assertThat(completionSuccesses.get()
                    + completionConflicts.get()).isEqualTo(1);

            executeInTransaction(() -> {
                Task taskA = taskRepository.findById(taskAId).orElseThrow();
                Task taskB = taskRepository.findById(taskBId).orElseThrow();

                assertThat(taskB.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);

                if (completionSuccesses.get() == 1) {
                    assertThat(taskA.getStatus()).isEqualTo(TaskStatus.DONE);
                } else {
                    assertThat(taskA.getStatus()).isEqualTo(TaskStatus.TODO);
                }

                return null;
            });

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should prevent completing a dependent task while its dependency is canceled concurrently")
    void test_05() throws Exception {
        TestData data = createTestData();

        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        executeInTransaction(() -> {
            Task taskA = entityManager.find(Task.class, taskAId);
            Task taskB = entityManager.find(Task.class, taskBId);

            taskB.updatePlanning(
                    TaskStatus.IN_PROGRESS,
                    TaskPriority.MEDIUM,
                    null,
                    null
            );

            createDependency(taskA, taskB);

            return null;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger completionSuccesses = new AtomicInteger();
        AtomicInteger completionConflicts = new AtomicInteger();
        AtomicInteger cancellationSuccesses = new AtomicInteger();

        try {
            Future<?> completeFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskService.complete(taskAId, data.email());
                        completionSuccesses.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        completionConflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            Future<?> cancelFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskService.update(
                            taskBId,
                            "Task B",
                            "Integration test task",
                            TaskStatus.CANCELED,
                            TaskPriority.MEDIUM,
                            null,
                            null,
                            null,
                            data.email()
                    );

                    cancellationSuccesses.incrementAndGet();

                    return null;
                });

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            completeFuture.get(30, TimeUnit.SECONDS);
            cancelFuture.get(30, TimeUnit.SECONDS);

            assertThat(cancellationSuccesses.get()).isEqualTo(1);
            assertThat(completionSuccesses.get()).isZero();
            assertThat(completionConflicts.get()).isEqualTo(1);

            executeInTransaction(() -> {
                Task taskA = taskRepository.findById(taskAId).orElseThrow();
                Task taskB = taskRepository.findById(taskBId).orElseThrow();

                assertThat(taskA.getStatus()).isEqualTo(TaskStatus.TODO);
                assertThat(taskB.getStatus()).isEqualTo(TaskStatus.CANCELED);

                return null;
            });

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should serialize task reopening and dependency creation")
    void test_06() throws Exception {
        TestData data = createTestData();

        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        executeInTransaction(() -> {
            Task taskA = entityManager.find(Task.class, taskAId);

            taskA.updatePlanning(
                    TaskStatus.IN_PROGRESS,
                    TaskPriority.MEDIUM,
                    null,
                    null
            );

            return null;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger successes = new AtomicInteger();

        try {
            Future<?> updateFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskService.update(
                            taskAId,
                            "Task A",
                            "Integration test task",
                            TaskStatus.TODO,
                            TaskPriority.MEDIUM,
                            null,
                            null,
                            null,
                            data.email()
                    );

                    successes.incrementAndGet();

                    return null;
                });

                return null;
            });

            Future<?> dependencyFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskDependencyService.addDependency(
                            data.email(),
                            data.projectId(),
                            taskAId,
                            taskBId
                    );

                    successes.incrementAndGet();

                    return null;
                });

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            updateFuture.get(30, TimeUnit.SECONDS);
            dependencyFuture.get(30, TimeUnit.SECONDS);

            assertThat(successes.get()).isEqualTo(2);

            executeInTransaction(() -> {
                Task taskA = taskRepository.findById(taskAId).orElseThrow();

                assertThat(taskA.getStatus()).isEqualTo(TaskStatus.TODO);

                assertThat(taskDependencyRepository
                        .existsByTaskIdAndDependsOnTaskId(taskAId, taskBId))
                        .isTrue();

                assertThat(taskDependencyRepository
                        .hasPendingDependencies(taskAId))
                        .isTrue();

                return null;
            });

        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    @DisplayName("Should serialize task completion and removal of its last dependency")
    void test_07() throws Exception {
        TestData data = createTestData();

        Long taskAId = data.taskAId();
        Long taskBId = data.taskBId();

        executeInTransaction(() -> {
            Task taskA = entityManager.find(Task.class, taskAId);
            Task taskB = entityManager.find(Task.class, taskBId);
            User testOwner = entityManager.find(User.class, data.ownerId());

            taskA.assignTo(testOwner);

            taskB.updatePlanning(
                    TaskStatus.IN_PROGRESS,
                    TaskPriority.MEDIUM,
                    null,
                    null
            );

            createDependency(taskA, taskB);

            return null;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        AtomicInteger completionSuccesses = new AtomicInteger();
        AtomicInteger completionConflicts = new AtomicInteger();

        try {
            Future<?> completeFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    executeInTransaction(() -> {
                        taskService.complete(taskAId, data.email());
                        completionSuccesses.incrementAndGet();
                        return null;
                    });
                } catch (ResponseStatusException exception) {
                    if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                        completionConflicts.incrementAndGet();
                    } else {
                        throw exception;
                    }
                }

                return null;
            });

            Future<?> removeFuture = executor.submit(() -> {
                ready.countDown();
                start.await();

                executeInTransaction(() -> {
                    taskDependencyService.removeDependency(
                            data.email(),
                            data.projectId(),
                            taskAId,
                            taskBId
                    );

                    return null;
                });

                return null;
            });

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();

            start.countDown();

            completeFuture.get(30, TimeUnit.SECONDS);
            removeFuture.get(30, TimeUnit.SECONDS);

            assertThat(completionSuccesses.get()
                    + completionConflicts.get()).isEqualTo(1);

            verify(notificationService, times(1))
                    .notifyTaskUnblocked(any(Task.class));

            executeInTransaction(() -> {
                Task taskA = taskRepository.findById(taskAId).orElseThrow();

                assertThat(taskDependencyRepository.findAllByTaskId(taskAId))
                        .isEmpty();

                if (completionSuccesses.get() == 1) {
                    assertThat(taskA.getStatus()).isEqualTo(TaskStatus.DONE);
                } else {
                    assertThat(taskA.getStatus()).isEqualTo(TaskStatus.TODO);
                }

                return null;
            });

        } finally {
            executor.shutdownNow();
        }
    }
}