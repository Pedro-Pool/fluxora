package com.fluxora.service;

import com.fluxora.config.AbstractIntegrationTest;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.NotificationRepository;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class TaskDependencyServiceTest extends AbstractIntegrationTest {

    @Autowired
    private TaskDependencyService taskDependencyService;

    @Autowired
    private TaskDependencyRepository taskDependencyRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @MockitoSpyBean
    private NotificationService notificationService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private NotificationRepository notificationRepository;

    private User owner;
    private Project project;

    @BeforeEach
    void setUp() {
        owner = createUser("Owner", "owner@example.com");

        project = createProject("Owner Project", owner);

        createProjectMember(project, owner, ProjectRole.OWNER);

        entityManager.flush();
    }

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
    private Task createSubtask(String title, TaskStatus status, Task parent) {
        Task subtask = new Task(title, "Integration test subtask");
        subtask.assignTo(project);
        subtask.setCreatedBy(owner);
        subtask.updatePlanning(status, TaskPriority.MEDIUM, null, null);

        parent.addSubtask(subtask);

        entityManager.persist(subtask);
        entityManager.flush();

        return subtask;
    }

    private void createDependency(Task task, Task dependsOnTask) {
        TaskDependency dependency = new TaskDependency(task, dependsOnTask);

        entityManager.persist(dependency);
        entityManager.flush();
    }

    private void assertConflict(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable operation
    ) {
        assertThatThrownBy(operation)
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode())
                                .isEqualTo(HttpStatus.CONFLICT)
                );
    }

    private void assertNotFound(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable operation
    ) {
        assertThatThrownBy(operation)
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode())
                                .isEqualTo(HttpStatus.NOT_FOUND)
                );
    }

    @Test
    @DisplayName("Should create a valid dependency successfully")
    void test_01() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependsOnTask = createTask("Task B", TaskStatus.TODO);

        TaskDependency result = taskDependencyService.addDependency(
                owner.getEmail(),
                task.getProject().getId(),
                task.getId(),
                dependsOnTask.getId()
        );

        assertThat(result.getId()).isNotNull();
        assertThat(result.getTask().getId()).isEqualTo(task.getId());
        assertThat(result.getDependsOnTask().getId())
                .isEqualTo(dependsOnTask.getId());

        assertThat(entityManager.find(TaskDependency.class, result.getId()))
                .isNotNull();
    }

    @Test
    @DisplayName("Should reject dependency when task depends on itself")
    void test_02() {
        Task task = createTask("Task A", TaskStatus.TODO);

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                task.getId()
        ));

        assertThat(entityManager.createQuery(
                        "SELECT COUNT(td) FROM TaskDependency td WHERE td.task.id = :taskId",
                        Long.class
                )
                .setParameter("taskId", task.getId())
                .getSingleResult()).isZero();
    }

    @Test
    @DisplayName("Should reject dependency between tasks from different projects")
    void test_03() {
        Task task = createTask("Task A", TaskStatus.TODO);

        User anotherUser = createUser(
                "Another User",
                "another@example.com"
        );

        Project anotherProject = createProject(
                "Another Project",
                anotherUser
        );

        createProjectMember(anotherProject, owner, ProjectRole.MEMBER);

        Task anotherTask = new Task(
                "Task B",
                "Another project task"
        );

        anotherTask.assignTo(anotherProject);
        anotherTask.setCreatedBy(anotherUser);
        anotherTask.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(anotherTask);
        entityManager.flush();

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                anotherTask.getId()
        ));
    }

    @Test
    @DisplayName("Should reject duplicate dependencies")
    void test_04() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependsOnTask = createTask("Task B", TaskStatus.TODO);

        taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        );

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));

        Long count = entityManager.createQuery(
                        "SELECT COUNT(td) FROM TaskDependency td WHERE td.task.id = :taskId",
                        Long.class
                )
                .setParameter("taskId", task.getId())
                .getSingleResult();

        assertThat(count).isEqualTo(1);

        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject direct circular dependencies")
    void test_05() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);

        createDependency(taskA, taskB);

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                taskB.getId(),
                taskA.getId()
        ));

        assertThat(entityManager.createQuery(
                        "SELECT COUNT(td) FROM TaskDependency td WHERE td.task.id = :taskId",
                        Long.class
                )
                .setParameter("taskId", taskA.getId())
                .getSingleResult()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject transitive circular dependencies")
    void test_06() {
        Task taskA = createTask("Task A", TaskStatus.TODO);
        Task taskB = createTask("Task B", TaskStatus.TODO);
        Task taskC = createTask("Task C", TaskStatus.TODO);

        createDependency(taskA, taskB);
        createDependency(taskB, taskC);

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                taskC.getId(),
                taskA.getId()
        ));

        assertThat(entityManager.createQuery(
                        "SELECT COUNT(td) FROM TaskDependency td WHERE td.task.id IN :taskIds",
                        Long.class
                )
                .setParameter("taskIds", List.of(taskA.getId(), taskB.getId(), taskC.getId()))
                .getSingleResult()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should reject pending TODO dependency for completed task")
    void test_07() {
        Task task = createTask("Completed Task", TaskStatus.DONE);
        Task dependsOnTask = createTask("Pending Task", TaskStatus.TODO);

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));
    }

    @Test
    @DisplayName("Should reject pending IN_PROGRESS dependency for completed task")
    void test_08() {
        Task task = createTask("Completed Task", TaskStatus.DONE);
        Task dependsOnTask = createTask(
                "In Progress Task",
                TaskStatus.IN_PROGRESS
        );

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));
    }

    @Test
    @DisplayName("Should reject pending CANCELED dependency for completed task")
    void test_09() {
        Task task = createTask("Completed Task", TaskStatus.DONE);
        Task dependsOnTask = createTask(
                "Canceled Task",
                TaskStatus.CANCELED
        );

        assertConflict(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));
    }

    @Test
    @DisplayName("Should accept completed dependency for completed task")
    void test_10() {
        Task task = createTask("Completed Task", TaskStatus.DONE);
        Task dependsOnTask = createTask(
                "Another Completed Task",
                TaskStatus.DONE
        );

        TaskDependency result = taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        );

        assertThat(result.getId()).isNotNull();
        assertThat(result.getTask().getId()).isEqualTo(task.getId());
        assertThat(result.getDependsOnTask().getId())
                .isEqualTo(dependsOnTask.getId());
    }

    @Test
    @DisplayName("Should reject when user has no access to dependent task")
    void test_11() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependsOnTask = createTask("Task B", TaskStatus.TODO);

        User anotherUser = createUser(
                "Another User",
                "another@example.com"
        );

        Project anotherProject = createProject(
                "Another Project",
                anotherUser
        );

        createProjectMember(
                anotherProject,
                anotherUser,
                ProjectRole.OWNER
        );

        assertNotFound(() -> taskDependencyService.addDependency(
                anotherUser.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));
    }

    @Test
    @DisplayName("Should reject when user has no access to dependency task")
    void test_12() {
        Task task = createTask("Task A", TaskStatus.TODO);

        User anotherUser = createUser(
                "Another User",
                "another@example.com"
        );

        Project anotherProject = createProject(
                "Another Project",
                anotherUser
        );

        createProjectMember(
                anotherProject,
                anotherUser,
                ProjectRole.OWNER
        );

        Task dependsOnTask = new Task(
                "Task B",
                "Another project task"
        );

        dependsOnTask.assignTo(anotherProject);
        dependsOnTask.setCreatedBy(anotherUser);
        dependsOnTask.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(dependsOnTask);
        entityManager.flush();

        assertNotFound(() -> taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependsOnTask.getId()
        ));
    }

    @Test
    @DisplayName("Should remove existing dependency")
    void test_13() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        );

        assertThat(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                task.getId(),
                dependency.getId()
        )).isFalse();

        verify(notificationService).notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should return not found when dependency does not exist")
    void test_14() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        assertNotFound(() -> taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        ));
    }
    @Test
    @DisplayName("Should keep task blocked when other pending dependencies remain")
    void test_15() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency1 = createTask("Dependency 1", TaskStatus.TODO);
        Task dependency2 = createTask("Dependency 2", TaskStatus.IN_PROGRESS);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency1.getId()
        );

        assertThat(taskDependencyRepository.hasPendingDependencies(task.getId()))
                .isTrue();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should notify assignee when last pending dependency is removed")
    void test_16() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        );

        verify(notificationService).notifyTaskUnblocked(
                org.mockito.ArgumentMatchers.argThat(
                        notifiedTask -> notifiedTask.getId().equals(task.getId())
                )
        );
    }
    @Test
    @DisplayName("Should not notify when task has no assignee")
    void test_17() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo((User) null);

        createDependency(task, dependency);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        );

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when task is not TODO")
    void test_18() {
        Task task = createTask("Task", TaskStatus.IN_PROGRESS);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        );

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when task remains blocked")
    void test_19() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency1 = createTask("Dependency 1", TaskStatus.TODO);
        Task dependency2 = createTask("Dependency 2", TaskStatus.CANCELED);

        task.assignTo(owner);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        taskDependencyService.removeDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency1.getId()
        );

        assertThat(taskDependencyRepository.hasPendingDependencies(task.getId()))
                .isTrue();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should prevent completing a task with pending dependencies")
    void test_20() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        assertThatThrownBy(() -> taskService.complete(
                task.getId(),
                owner.getEmail()
        ))
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode())
                                .isEqualTo(HttpStatus.CONFLICT)
                );

        entityManager.refresh(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }
    @Test
    @DisplayName("Should allow completing a task when all dependencies are DONE")
    void test_21() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.DONE);

        createDependency(task, dependency);

        Task result = taskService.complete(task.getId(), owner.getEmail());

        assertThat(result.getStatus()).isEqualTo(TaskStatus.DONE);
    }
    @Test
    @DisplayName("Should prevent starting a task with pending dependencies through update")
    void test_22() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        assertThatThrownBy(() -> taskService.update(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                TaskStatus.IN_PROGRESS,
                task.getPriority(),
                task.getDueDate(),
                task.getDueTime(),
                null,
                owner.getEmail()
        )).isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT)
        );

        entityManager.refresh(task);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }
    @Test
    @DisplayName("Should prevent completing a task through update with pending dependencies")
    void test_23() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        assertThatThrownBy(() -> taskService.update(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                TaskStatus.DONE,
                task.getPriority(),
                task.getDueDate(),
                task.getDueTime(),
                null,
                owner.getEmail()
        )).isInstanceOfSatisfying(
                ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT)
        );

        entityManager.refresh(task);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    @DisplayName("Should allow reopening a task with pending dependencies")
    void test_24() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        task.completed();
        entityManager.flush();

        Task result = taskService.reopen(task.getId(), owner.getEmail());

        assertThat(result.getStatus()).isEqualTo(TaskStatus.TODO);
    }
    @Test
    @DisplayName("Should allow canceling a task with pending dependencies")
    void test_25() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        Task result = taskService.cancel(
                task.getId(),
                owner.getEmail(),
                RecurrenceCancellationScope.THIS_OCCURRENCE
        );

        assertThat(result.getStatus()).isEqualTo(TaskStatus.CANCELED);
    }
    @Test
    @DisplayName("Should keep task IN_PROGRESS when its dependency is reopened")
    void test_26() {
        Task task = createTask("Task", TaskStatus.IN_PROGRESS);
        Task dependency = createTask("Dependency", TaskStatus.DONE);

        createDependency(task, dependency);

        taskService.update(
                dependency.getId(),
                dependency.getTitle(),
                dependency.getDescription(),
                TaskStatus.TODO,
                dependency.getPriority(),
                dependency.getDueDate(),
                dependency.getDueTime(),
                null,
                owner.getEmail()
        );

        entityManager.refresh(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }
    @Test
    @DisplayName("Should allow adding a pending dependency to an IN_PROGRESS task without changing its status")
    void test_27() {
        Task task = createTask("Task", TaskStatus.IN_PROGRESS);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        TaskDependency result = taskDependencyService.addDependency(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                dependency.getId()
        );

        assertThat(result).isNotNull();
        assertThat(result.getTask().getId()).isEqualTo(task.getId());
        assertThat(result.getDependsOnTask().getId()).isEqualTo(dependency.getId());

        entityManager.flush();
        entityManager.refresh(task);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(taskDependencyRepository.hasPendingDependencies(task.getId())).isTrue();
    }
    @Test
    @DisplayName("Should notify assignee when deleting a dependency unblocks a TODO task")
    void test_28() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        entityManager.flush();

        assertThat(taskDependencyRepository
                .findDependentTaskIdsByDependsOnTaskIds(Set.of(dependencyId)))
                .contains(taskId);

        assertThat(entityManager.find(Task.class, taskId).getAssignee().getId())
                .isEqualTo(owner.getId());

        taskService.delete(dependencyId, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.TODO);

        assertThat(taskDependencyRepository.findAllByTaskId(taskId))
                .isEmpty();

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        verify(notificationService, times(1))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when deleting a dependency but another pending dependency remains")
    void test_29() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency1 = createTask("Dependency 1", TaskStatus.TODO);
        Task dependency2 = createTask("Dependency 2", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        Long taskId = task.getId();
        Long dependency1Id = dependency1.getId();

        taskService.delete(dependency1Id, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.TODO);

        assertThat(taskDependencyRepository.findAllByTaskId(taskId))
                .hasSize(1);

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isTrue();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when deleting a dependency of an IN_PROGRESS task")
    void test_30() {
        Task task = createTask("Task", TaskStatus.IN_PROGRESS);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);

        assertThat(taskDependencyRepository.findAllByTaskId(taskId))
                .isEmpty();

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when deleting a dependency of a task without assignee")
    void test_31() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(task, dependency);

        assertThat(task.getAssignee()).isNull();

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.TODO);

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should remove subtask dependencies when deleting parent task")
    void test_32() {
        Task parent = createTask("Parent", TaskStatus.TODO);
        Task subtask = createSubtask("Subtask", TaskStatus.TODO, parent);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        createDependency(subtask, dependency);

        Long parentId = parent.getId();
        Long subtaskId = subtask.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(parentId, owner.getEmail());

        assertThat(entityManager.find(Task.class, parentId)).isNull();
        assertThat(entityManager.find(Task.class, subtaskId)).isNull();

        assertThat(taskDependencyRepository.findAllByTaskId(subtaskId))
                .isEmpty();

        assertThat(taskDependencyRepository.findAllByDependsOnTaskId(subtaskId))
                .isEmpty();

        assertThat(entityManager.find(Task.class, dependencyId)).isNotNull();
    }
    @Test
    @DisplayName("Should notify all dependent tasks when deleting a shared dependency")
    void test_33() {
        Task task1 = createTask("Task 1", TaskStatus.TODO);
        Task task2 = createTask("Task 2", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task1.assignTo(owner);
        task2.assignTo(owner);

        createDependency(task1, dependency);
        createDependency(task2, dependency);

        Long task1Id = task1.getId();
        Long task2Id = task2.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        assertThat(taskDependencyRepository.hasPendingDependencies(task1Id))
                .isFalse();

        assertThat(taskDependencyRepository.hasPendingDependencies(task2Id))
                .isFalse();

        verify(notificationService, times(2))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should send only one notification when multiple deleted tasks unblock the same task")
    void test_34() {
        Task parent = createTask("Parent", TaskStatus.TODO);
        Task subtask1 = createSubtask("Subtask 1", TaskStatus.TODO, parent);
        Task subtask2 = createSubtask("Subtask 2", TaskStatus.TODO, parent);
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);

        dependentTask.assignTo(owner);

        createDependency(dependentTask, subtask1);
        createDependency(dependentTask, subtask2);

        Long parentId = parent.getId();
        Long dependentTaskId = dependentTask.getId();

        taskService.delete(parentId, owner.getEmail());

        assertThat(entityManager.find(Task.class, parentId)).isNull();
        assertThat(entityManager.find(Task.class, dependentTaskId)).isNotNull();

        assertThat(taskDependencyRepository.hasPendingDependencies(dependentTaskId))
                .isFalse();

        verify(notificationService, times(1))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when deleting a dependency of a DONE task")
    void test_35() {
        Task task = createTask("Task", TaskStatus.DONE);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.DONE);

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should not notify when deleting a dependency of a CANCELED task")
    void test_36() {
        Task task = createTask("Task", TaskStatus.CANCELED);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        Task updatedTask = entityManager.find(Task.class, taskId);

        assertThat(updatedTask).isNotNull();
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.CANCELED);

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        verify(notificationService, never())
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should notify when deleting the last pending dependency")
    void test_37() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task pendingDependency = createTask("Pending dependency", TaskStatus.TODO);
        Task completedDependency = createTask("Completed dependency", TaskStatus.DONE);

        task.assignTo(owner);

        createDependency(task, pendingDependency);
        createDependency(task, completedDependency);

        Long taskId = task.getId();
        Long pendingDependencyId = pendingDependency.getId();

        taskService.delete(pendingDependencyId, owner.getEmail());

        assertThat(taskDependencyRepository.hasPendingDependencies(taskId))
                .isFalse();

        assertThat(taskDependencyRepository.findAllByTaskId(taskId))
                .hasSize(1);

        verify(notificationService, times(1))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should notify only TODO tasks when deleting a shared dependency")
    void test_38() {
        Task todoTask = createTask("TODO task", TaskStatus.TODO);
        Task inProgressTask = createTask("IN_PROGRESS task", TaskStatus.IN_PROGRESS);
        Task doneTask = createTask("DONE task", TaskStatus.DONE);
        Task canceledTask = createTask("CANCELED task", TaskStatus.CANCELED);

        Task dependency = createTask("Dependency", TaskStatus.TODO);

        todoTask.assignTo(owner);
        inProgressTask.assignTo(owner);
        doneTask.assignTo(owner);
        canceledTask.assignTo(owner);

        createDependency(todoTask, dependency);
        createDependency(inProgressTask, dependency);
        createDependency(doneTask, dependency);
        createDependency(canceledTask, dependency);

        Long todoTaskId = todoTask.getId();
        Long inProgressTaskId = inProgressTask.getId();
        Long doneTaskId = doneTask.getId();
        Long canceledTaskId = canceledTask.getId();
        Long dependencyId = dependency.getId();

        taskService.delete(dependencyId, owner.getEmail());

        assertThat(taskDependencyRepository.hasPendingDependencies(todoTaskId))
                .isFalse();

        assertThat(taskDependencyRepository.hasPendingDependencies(inProgressTaskId))
                .isFalse();

        assertThat(taskDependencyRepository.hasPendingDependencies(doneTaskId))
                .isFalse();

        assertThat(taskDependencyRepository.hasPendingDependencies(canceledTaskId))
                .isFalse();

        verify(notificationService, times(1))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should preserve previous notifications when task becomes unblocked")
    void test_39() {
        Task task = createTask("Task", TaskStatus.TODO);
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        task.assignTo(owner);

        createDependency(task, dependency);

        Long taskId = task.getId();
        Long dependencyId = dependency.getId();

        Notification previousNotification = new Notification(
                owner,
                taskId,
                "Previous notification",
                "This notification must be preserved"
        );

        entityManager.persist(previousNotification);
        entityManager.flush();

        taskService.delete(dependencyId, owner.getEmail());

        Long notificationCount = entityManager.createQuery(
                        "SELECT COUNT(n) FROM Notification n WHERE n.taskId = :taskId",
                        Long.class
                )
                .setParameter("taskId", taskId)
                .getSingleResult();

        assertThat(notificationCount).isEqualTo(2L);

        verify(notificationService, times(1))
                .notifyTaskUnblocked(any(Task.class));
    }
    @Test
    @DisplayName("Should remove incoming and outgoing dependencies when deleting a task")
    void test_40() {
        Task blocker = createTask("Blocker", TaskStatus.TODO);
        Task middleTask = createTask("Middle task", TaskStatus.TODO);
        Task dependentTask = createTask("Dependent task", TaskStatus.IN_PROGRESS);

        createDependency(middleTask, blocker);
        createDependency(dependentTask, middleTask);

        Long blockerId = blocker.getId();
        Long middleTaskId = middleTask.getId();
        Long dependentTaskId = dependentTask.getId();

        taskService.delete(middleTaskId, owner.getEmail());

        assertThat(entityManager.find(Task.class, middleTaskId)).isNull();

        assertThat(entityManager.find(Task.class, blockerId)).isNotNull();
        assertThat(entityManager.find(Task.class, dependentTaskId)).isNotNull();

        assertThat(taskDependencyRepository.findAllByTaskId(middleTaskId))
                .isEmpty();

        assertThat(taskDependencyRepository.findAllByDependsOnTaskId(middleTaskId))
                .isEmpty();

        assertThat(taskDependencyRepository.findAllByTaskId(dependentTaskId))
                .isEmpty();
    }
    @Test
    @DisplayName("Should create TODO task with pending dependency")
    void test_41() {
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        Task createdTask = taskService.create(
                project.getId(),
                "New task",
                "Task with dependency",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        );

        assertThat(createdTask.getId()).isNotNull();
        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.TODO);

        assertThat(taskDependencyRepository.findAllByTaskId(createdTask.getId()))
                .hasSize(1);

        assertThat(taskDependencyRepository.hasPendingDependencies(createdTask.getId()))
                .isTrue();
    }
    @Test
    @DisplayName("Should reject creating IN_PROGRESS task with pending dependency")
    void test_42() {
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        assertConflict(() -> taskService.create(
                project.getId(),
                "New task",
                "Task with dependency",
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        ));

        assertThat(taskRepository.findAll())
                .noneMatch(task -> task.getTitle().equals("New task"));
    }
    @Test
    @DisplayName("Should create IN_PROGRESS task when all dependencies are DONE")
    void test_43() {
        Task dependency = createTask("Dependency", TaskStatus.DONE);

        Task createdTask = taskService.create(
                project.getId(),
                "New task",
                "Task with completed dependency",
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        );

        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);

        assertThat(taskDependencyRepository.findAllByTaskId(createdTask.getId()))
                .hasSize(1);

        assertThat(taskDependencyRepository.hasPendingDependencies(createdTask.getId()))
                .isFalse();
    }
    @Test
    @DisplayName("Should reject creating DONE task with pending dependency")
    void test_44() {
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        assertConflict(() -> taskService.create(
                project.getId(),
                "New task",
                "Task with pending dependency",
                TaskStatus.DONE,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        ));
    }
    @Test
    @DisplayName("Should create DONE task when all dependencies are DONE")
    void test_45() {
        Task dependency1 = createTask("Dependency 1", TaskStatus.DONE);
        Task dependency2 = createTask("Dependency 2", TaskStatus.DONE);

        Task createdTask = taskService.create(
                project.getId(),
                "Completed task",
                "Task with completed dependencies",
                TaskStatus.DONE,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency1.getId(), dependency2.getId()),
                owner.getEmail()
        );

        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.DONE);

        assertThat(taskDependencyRepository.findAllByTaskId(createdTask.getId()))
                .hasSize(2);

        assertThat(taskDependencyRepository.hasPendingDependencies(createdTask.getId()))
                .isFalse();
    }
    @Test
    @DisplayName("Should create CANCELED task with pending dependency")
    void test_46() {
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        Task createdTask = taskService.create(
                project.getId(),
                "Canceled task",
                "Task with pending dependency",
                TaskStatus.CANCELED,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        );

        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.CANCELED);

        assertThat(taskDependencyRepository.findAllByTaskId(createdTask.getId()))
                .hasSize(1);

        assertThat(taskDependencyRepository.hasPendingDependencies(createdTask.getId()))
                .isTrue();
    }
    @Test
    @DisplayName("Should create task with multiple dependencies")
    void test_47() {
        Task dependency1 = createTask("Dependency 1", TaskStatus.TODO);
        Task dependency2 = createTask("Dependency 2", TaskStatus.DONE);
        Task dependency3 = createTask("Dependency 3", TaskStatus.IN_PROGRESS);

        Task createdTask = taskService.create(
                project.getId(),
                "New task",
                "Task with multiple dependencies",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(
                        dependency1.getId(),
                        dependency2.getId(),
                        dependency3.getId()
                ),
                owner.getEmail()
        );

        assertThat(taskDependencyRepository.findAllByTaskId(createdTask.getId()))
                .hasSize(3);

        assertThat(taskDependencyRepository.hasPendingDependencies(createdTask.getId()))
                .isTrue();
    }
    @Test
    @DisplayName("Should reject dependency from another project")
    void test_48() {
        Project anotherProject = createProject("Another project", owner);
        createProjectMember(anotherProject, owner, ProjectRole.OWNER);

        Task dependency = new Task("External dependency", "Another project task");
        dependency.assignTo(anotherProject);
        dependency.setCreatedBy(owner);
        dependency.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(dependency);
        entityManager.flush();

        assertConflict(() -> taskService.create(
                project.getId(),
                "New task",
                "Task with external dependency",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId()),
                owner.getEmail()
        ));
    }
    @Test
    @DisplayName("Should reject duplicate dependencies during task creation")
    void test_49() {
        Task dependency = createTask("Dependency", TaskStatus.TODO);

        assertConflict(() -> taskService.create(
                project.getId(),
                "New task",
                "Task with duplicate dependencies",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(dependency.getId(), dependency.getId()),
                owner.getEmail()
        ));
    }
    @Test
    @DisplayName("Should reject dependency that does not exist")
    void test_50() {
        assertNotFound(() -> taskService.create(
                project.getId(),
                "New task",
                "Task with nonexistent dependency",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                List.of(Long.MAX_VALUE),
                owner.getEmail()
        ));
    }
    @Test
    @DisplayName("Should notify assignee when the last dependency is completed")
    void test_51() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        verify(notificationService, times(1))
                .notifyTaskUnblocked(dependentTask);
    }
    @Test
    @DisplayName("Should not notify when another dependency is still pending")
    void test_52() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency1 = createTask("Dependency 1", TaskStatus.IN_PROGRESS);
        Task dependency2 = createTask("Dependency 2", TaskStatus.TODO);

        createDependency(dependentTask, dependency1);
        createDependency(dependentTask, dependency2);

        entityManager.flush();

        taskService.complete(dependency1.getId(), owner.getEmail());

        verify(notificationService, never())
                .notifyTaskUnblocked(dependentTask);
    }
    @Test
    @DisplayName("Should not notify again when completing an already completed dependency")
    void test_53() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        taskService.complete(dependency.getId(), owner.getEmail());

        verify(notificationService, times(1))
                .notifyTaskUnblocked(dependentTask);
    }
    @Test
    @DisplayName("Should notify again when dependency is completed after reopening")
    void test_54() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        taskService.update(
                dependency.getId(),
                dependency.getTitle(),
                dependency.getDescription(),
                TaskStatus.IN_PROGRESS,
                dependency.getPriority(),
                dependency.getDueDate(),
                dependency.getDueTime(),
                owner.getId(),
                owner.getEmail()
        );

        taskService.complete(dependency.getId(), owner.getEmail());

        verify(notificationService, times(2))
                .notifyTaskUnblocked(dependentTask);
    }
    @Test
    @DisplayName("Should persist unblock notification in database")
    void test_55() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();
        entityManager.clear();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(notification ->
                        notification.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).hasSize(1);

        Notification notification = notifications.getFirst();

        assertThat(notification.getUser().getId()).isEqualTo(owner.getId());
        assertThat(notification.getReminder()).isNull();
        assertThat(notification.getTitle()).isEqualTo("Task unlocked");
    }
    @Test
    @DisplayName("Should preserve previous notifications across unblock cycles")
    void test_56() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        taskService.update(
                dependency.getId(),
                dependency.getTitle(),
                dependency.getDescription(),
                TaskStatus.IN_PROGRESS,
                dependency.getPriority(),
                dependency.getDueDate(),
                dependency.getDueTime(),
                owner.getId(),
                owner.getEmail()
        );

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();
        entityManager.clear();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(notification ->
                        notification.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).hasSize(2);

        assertThat(notifications)
                .allSatisfy(notification -> {
                    assertThat(notification.getUser().getId()).isEqualTo(owner.getId());
                    assertThat(notification.getReminder()).isNull();
                });
    }
    @Test
    @DisplayName("Should not persist notification when dependent task has no assignee")
    void test_57() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).isEmpty();
    }
    @Test
    @DisplayName("Should not notify dependent task that is already in progress")
    void test_58() {
        Task dependentTask = createTask("Dependent task", TaskStatus.IN_PROGRESS);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).isEmpty();
    }
    @Test
    @DisplayName("Should not notify dependent task that is already completed")
    void test_59() {
        Task dependentTask = createTask("Dependent task", TaskStatus.DONE);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).isEmpty();
    }
    @Test
    @DisplayName("Should not notify dependent task that is canceled")
    void test_60() {
        Task dependentTask = createTask("Dependent task", TaskStatus.CANCELED);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).isEmpty();
    }
    @Test
    @DisplayName("Should notify the current assignee after reassignment")
    void test_61() {
        User newAssignee = createUser("New Assignee", "newassignee@example.com");
        createProjectMember(project, newAssignee, ProjectRole.MEMBER);

        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency = createTask("Dependency", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency);

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();

        taskService.update(
                dependency.getId(),
                dependency.getTitle(),
                dependency.getDescription(),
                TaskStatus.IN_PROGRESS,
                dependency.getPriority(),
                dependency.getDueDate(),
                dependency.getDueTime(),
                owner.getId(),
                owner.getEmail()
        );

        taskService.update(
                dependentTask.getId(),
                dependentTask.getTitle(),
                dependentTask.getDescription(),
                TaskStatus.TODO,
                dependentTask.getPriority(),
                dependentTask.getDueDate(),
                dependentTask.getDueTime(),
                newAssignee.getId(),
                owner.getEmail()
        );

        entityManager.flush();

        taskService.complete(dependency.getId(), owner.getEmail());

        entityManager.flush();
        entityManager.clear();

        List<Notification> notifications = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notifications).hasSize(2);

        assertThat(notifications)
                .extracting(n -> n.getUser().getId())
                .containsExactlyInAnyOrder(owner.getId(), newAssignee.getId());
    }
    @Test
    @DisplayName("Should notify only after all dependencies are completed")
    void test_62() {
        Task dependentTask = createTask("Dependent task", TaskStatus.TODO);
        dependentTask.assignTo(owner);

        Task dependency1 = createTask("Dependency 1", TaskStatus.IN_PROGRESS);
        Task dependency2 = createTask("Dependency 2", TaskStatus.IN_PROGRESS);

        createDependency(dependentTask, dependency1);
        createDependency(dependentTask, dependency2);

        entityManager.flush();

        taskService.complete(dependency1.getId(), owner.getEmail());

        entityManager.flush();

        List<Notification> notificationsAfterFirst = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notificationsAfterFirst).isEmpty();

        taskService.complete(dependency2.getId(), owner.getEmail());

        entityManager.flush();
        entityManager.clear();

        List<Notification> notificationsAfterSecond = notificationRepository.findAll()
                .stream()
                .filter(n -> n.getTaskId().equals(dependentTask.getId()))
                .toList();

        assertThat(notificationsAfterSecond).hasSize(1);
        assertThat(notificationsAfterSecond.getFirst().getUser().getId())
                .isEqualTo(owner.getId());
    }
    @Test
    @DisplayName("Should return empty page when task has no dependencies")
    void test_63() {
        Task task = createTask("Task A", TaskStatus.TODO);

        var result = taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should return a task dependency")
    void test_64() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency = createTask("Task B", TaskStatus.TODO);

        createDependency(task, dependency);

        var result = taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().id())
                .isEqualTo(dependency.getId());
    }

    @Test
    @DisplayName("Should return multiple task dependencies")
    void test_65() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency1 = createTask("Task B", TaskStatus.TODO);
        Task dependency2 = createTask("Task C", TaskStatus.DONE);
        Task dependency3 = createTask("Task D", TaskStatus.CANCELED);

        createDependency(task, dependency1);
        createDependency(task, dependency2);
        createDependency(task, dependency3);

        var result = taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(3);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent())
                .extracting("id")
                .containsExactlyInAnyOrder(
                        dependency1.getId(),
                        dependency2.getId(),
                        dependency3.getId()
                );
    }

    @Test
    @DisplayName("Should paginate task dependencies")
    void test_66() {
        Task task = createTask("Task A", TaskStatus.TODO);

        Task dependency1 = createTask("Task B", TaskStatus.TODO);
        Task dependency2 = createTask("Task C", TaskStatus.TODO);
        Task dependency3 = createTask("Task D", TaskStatus.TODO);

        createDependency(task, dependency1);
        createDependency(task, dependency2);
        createDependency(task, dependency3);

        var firstPage = taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 2)
        );

        var secondPage = taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(1, 2)
        );

        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(secondPage.getContent()).hasSize(1);
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(secondPage.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should reject dependency listing when task does not exist")
    void test_67() {
        assertNotFound(() -> taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                Long.MAX_VALUE,
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }

    @Test
    @DisplayName("Should reject dependency listing when task belongs to another project")
    void test_68() {
        User anotherOwner = createUser("Another Owner", "another@example.com");
        Project anotherProject = createProject("Another Project", anotherOwner);

        createProjectMember(anotherProject, anotherOwner, ProjectRole.OWNER);

        Task task = new Task("Another Task", "Task from another project");
        task.assignTo(anotherProject);
        task.setCreatedBy(anotherOwner);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(task);
        entityManager.flush();

        assertNotFound(() -> taskDependencyService.findDependencies(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }

    @Test
    @DisplayName("Should reject dependency listing when user has no project access")
    void test_69() {
        User anotherUser = createUser("Another User", "another-user@example.com");

        assertNotFound(() -> taskDependencyService.findDependencies(
                anotherUser.getEmail(),
                project.getId(),
                createTask("Task A", TaskStatus.TODO).getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }
    @Test
    @DisplayName("Should return empty page when task has no dependents")
    void test_70() {
        Task task = createTask("Task A", TaskStatus.TODO);

        var result = taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("Should return a task dependent")
    void test_71() {
        Task dependency = createTask("Task A", TaskStatus.TODO);
        Task dependent = createTask("Task B", TaskStatus.TODO);

        createDependency(dependent, dependency);

        var result = taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                dependency.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().id())
                .isEqualTo(dependent.getId());
    }

    @Test
    @DisplayName("Should return multiple task dependents")
    void test_72() {
        Task dependency = createTask("Task A", TaskStatus.TODO);

        Task dependent1 = createTask("Task B", TaskStatus.TODO);
        Task dependent2 = createTask("Task C", TaskStatus.DONE);
        Task dependent3 = createTask("Task D", TaskStatus.CANCELED);

        createDependency(dependent1, dependency);
        createDependency(dependent2, dependency);
        createDependency(dependent3, dependency);

        var result = taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                dependency.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(3);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent())
                .extracting("id")
                .containsExactlyInAnyOrder(
                        dependent1.getId(),
                        dependent2.getId(),
                        dependent3.getId()
                );
    }

    @Test
    @DisplayName("Should paginate task dependents")
    void test_73() {
        Task dependency = createTask("Task A", TaskStatus.TODO);

        Task dependent1 = createTask("Task B", TaskStatus.TODO);
        Task dependent2 = createTask("Task C", TaskStatus.TODO);
        Task dependent3 = createTask("Task D", TaskStatus.TODO);

        createDependency(dependent1, dependency);
        createDependency(dependent2, dependency);
        createDependency(dependent3, dependency);

        var firstPage = taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                dependency.getId(),
                org.springframework.data.domain.PageRequest.of(0, 2)
        );

        var secondPage = taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                dependency.getId(),
                org.springframework.data.domain.PageRequest.of(1, 2)
        );

        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(secondPage.getContent()).hasSize(1);
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(secondPage.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should reject dependent listing when task does not exist")
    void test_74() {
        assertNotFound(() -> taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                Long.MAX_VALUE,
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }

    @Test
    @DisplayName("Should reject dependent listing when task belongs to another project")
    void test_75() {
        User anotherOwner = createUser("Another Owner", "another@example.com");
        Project anotherProject = createProject("Another Project", anotherOwner);

        createProjectMember(anotherProject, anotherOwner, ProjectRole.OWNER);

        Task task = new Task("Another Task", "Task from another project");
        task.assignTo(anotherProject);
        task.setCreatedBy(anotherOwner);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(task);
        entityManager.flush();

        assertNotFound(() -> taskDependencyService.findDependents(
                owner.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }

    @Test
    @DisplayName("Should reject dependent listing when user has no project access")
    void test_76() {
        User anotherUser = createUser("Another User", "another-user@example.com");

        Task task = createTask("Task A", TaskStatus.TODO);

        assertNotFound(() -> taskDependencyService.findDependents(
                anotherUser.getEmail(),
                project.getId(),
                task.getId(),
                org.springframework.data.domain.PageRequest.of(0, 10)
        ));
    }
    @Test
    @DisplayName("Should return unblocked status when task has no dependencies")
    void test_77() {
        Task task = createTask("Task A", TaskStatus.TODO);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.taskId()).isEqualTo(task.getId());
        assertThat(result.blocked()).isFalse();
        assertThat(result.totalDependencies()).isZero();
        assertThat(result.pendingDependencies()).isZero();
    }

    @Test
    @DisplayName("Should return unblocked status when all dependencies are DONE")
    void test_78() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency1 = createTask("Task B", TaskStatus.DONE);
        Task dependency2 = createTask("Task C", TaskStatus.DONE);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.blocked()).isFalse();
        assertThat(result.totalDependencies()).isEqualTo(2);
        assertThat(result.pendingDependencies()).isZero();
    }

    @Test
    @DisplayName("Should return blocked status when task has one pending dependency")
    void test_79() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency1 = createTask("Task B", TaskStatus.TODO);
        Task dependency2 = createTask("Task C", TaskStatus.DONE);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.blocked()).isTrue();
        assertThat(result.totalDependencies()).isEqualTo(2);
        assertThat(result.pendingDependencies()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should return blocked status when all dependencies are pending")
    void test_80() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency1 = createTask("Task B", TaskStatus.TODO);
        Task dependency2 = createTask("Task C", TaskStatus.IN_PROGRESS);

        createDependency(task, dependency1);
        createDependency(task, dependency2);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.blocked()).isTrue();
        assertThat(result.totalDependencies()).isEqualTo(2);
        assertThat(result.pendingDependencies()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should consider canceled dependency as pending")
    void test_81() {
        Task task = createTask("Task A", TaskStatus.TODO);
        Task dependency = createTask("Task B", TaskStatus.CANCELED);

        createDependency(task, dependency);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.blocked()).isTrue();
        assertThat(result.totalDependencies()).isEqualTo(1);
        assertThat(result.pendingDependencies()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should correctly count mixed DONE and pending dependencies")
    void test_82() {
        Task task = createTask("Task A", TaskStatus.TODO);

        Task done1 = createTask("Task B", TaskStatus.DONE);
        Task done2 = createTask("Task C", TaskStatus.DONE);
        Task pending1 = createTask("Task D", TaskStatus.TODO);
        Task pending2 = createTask("Task E", TaskStatus.CANCELED);

        createDependency(task, done1);
        createDependency(task, done2);
        createDependency(task, pending1);
        createDependency(task, pending2);

        var result = taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        );

        assertThat(result.blocked()).isTrue();
        assertThat(result.totalDependencies()).isEqualTo(4);
        assertThat(result.pendingDependencies()).isEqualTo(2);
    }

    @Test
    @DisplayName("Should reject dependency status when task does not exist")
    void test_83() {
        assertNotFound(() -> taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                Long.MAX_VALUE
        ));
    }

    @Test
    @DisplayName("Should reject dependency status when task belongs to another project")
    void test_84() {
        User anotherOwner = createUser("Another Owner", "another@example.com");
        Project anotherProject = createProject("Another Project", anotherOwner);

        createProjectMember(anotherProject, anotherOwner, ProjectRole.OWNER);

        Task task = new Task("Another Task", "Task from another project");
        task.assignTo(anotherProject);
        task.setCreatedBy(anotherOwner);
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null
        );

        entityManager.persist(task);
        entityManager.flush();

        assertNotFound(() -> taskDependencyService.getDependencyStatus(
                owner.getEmail(),
                project.getId(),
                task.getId()
        ));
    }

    @Test
    @DisplayName("Should reject dependency status when user has no project access")
    void test_85() {
        User anotherUser = createUser("Another User", "another-user@example.com");
        Task task = createTask("Task A", TaskStatus.TODO);

        assertNotFound(() -> taskDependencyService.getDependencyStatus(
                anotherUser.getEmail(),
                project.getId(),
                task.getId()
        ));
    }
}