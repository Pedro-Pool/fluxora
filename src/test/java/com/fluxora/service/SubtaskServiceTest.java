package com.fluxora.service;

import com.fluxora.dto.request.SubtaskRequest;
import com.fluxora.dto.response.SubtaskResponse;
import com.fluxora.dto.request.SubtaskUpdateRequest;
import com.fluxora.entity.*;
import com.fluxora.enums.TaskHistoryAction;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.exception.TaskNotFoundException;
import com.fluxora.repository.ProjectMemberRepository;
import com.fluxora.repository.TaskHistoryRepository;
import com.fluxora.repository.TaskRepository;
import com.fluxora.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubtaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskHistoryRepository taskHistoryRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @InjectMocks
    private SubtaskService subtaskService;

    private User user;
    private User assignee;
    private Project project;
    private Task parentTask;

    private static final String EMAIL = "test@fluxora.com";
    private static final Long USER_ID = 1L;
    private static final Long ASSIGNEE_ID = 2L;
    private static final Long PROJECT_ID = 10L;
    private static final Long TASK_ID = 100L;

    @BeforeEach
    void setUp() {
        user = new User("User test", EMAIL, "password-hash");
        ReflectionTestUtils.setField(user, "id", USER_ID);

        assignee = new User(
                "Assignee test",
                "assignee@fluxora.com",
                "password-hash"
        );
        ReflectionTestUtils.setField(assignee, "id", ASSIGNEE_ID);

        project = new Project("Project test", "project description");
        ReflectionTestUtils.setField(project, "id", PROJECT_ID);
        project.assignTo(user);

        parentTask = new Task("Parent task", "Parent description");
        ReflectionTestUtils.setField(parentTask, "id", TASK_ID);
        parentTask.assignTo(project);
        parentTask.setCreatedBy(user);
        parentTask.assignTo(assignee);
    }

    private void mockAuthenticatedUser() {
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));
    }

    private void mockParentTask() {
        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.of(parentTask));
    }


    @Test
    @DisplayName("Should create a subtask using the provided data")
    void test_01() {
        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 200L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("Subtask test", "Subtask description"),
                EMAIL
        );

        assertEquals(200L, response.id());
        assertEquals("Subtask test", response.title());
        assertEquals("Subtask description", response.description());
        assertEquals(TASK_ID, response.parentTaskId());
        assertEquals(ASSIGNEE_ID, response.assigneeId());

        verify(taskRepository).save(any(Task.class));
        verify(taskHistoryRepository).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should inherit the assignee from the parent task")
    void test_02() {
        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 201L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("Subtask test", "Description"),
                EMAIL
        );

        assertEquals(ASSIGNEE_ID, response.assigneeId());

        verify(taskRepository).save(any(Task.class));
    }

    @Test
    @DisplayName("Should create a subtask without an assignee")
    void test_03() {
        mockAuthenticatedUser();
        mockParentTask();

        parentTask.assignTo((User) null);

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 202L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("Subtask without assignee", null),
                EMAIL
        );

        assertNull(response.assigneeId());
        assertEquals("Subtask without assignee", response.title());

        verify(taskRepository).save(any(Task.class));
    }

    @Test
    @DisplayName("Should reopen a completed parent task when creating a subtask")
    void test_04() {
        parentTask.completed();

        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 203L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("New subtask", "Description"),
                EMAIL
        );

        assertEquals(TaskStatus.TODO, parentTask.getStatus());
        assertNull(parentTask.getCompletedAt());
        assertEquals(TASK_ID, response.parentTaskId());

        verify(taskRepository).save(any(Task.class));
    }

    @Test
    @DisplayName("Should register creation and reopening history correctly")
    void test_05() {
        parentTask.completed();

        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 204L);
                    return savedTask;
                });

        subtaskService.create(
                TASK_ID,
                new SubtaskRequest("New subtask", "Description"),
                EMAIL
        );

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(2)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        TaskHistory createdHistory = histories.stream()
                .filter(history -> history.getAction() == TaskHistoryAction.CREATED)
                .findFirst()
                .orElseThrow();

        TaskHistory reopenedHistory = histories.stream()
                .filter(history -> history.getAction() == TaskHistoryAction.REOPENED)
                .findFirst()
                .orElseThrow();

        assertSame(user, createdHistory.getUser());
        assertSame(project, createdHistory.getProject());
        assertEquals("New subtask", createdHistory.getTask().getTitle());

        assertSame(user, reopenedHistory.getUser());
        assertSame(project, reopenedHistory.getProject());
        assertSame(parentTask, reopenedHistory.getTask());

        assertEquals("status", reopenedHistory.getFieldName());
        assertEquals("DONE", reopenedHistory.getOldValue());
        assertEquals("TODO", reopenedHistory.getNewValue());
    }

    @Test
    @DisplayName("Should reject subtask creation when authenticated user is not found")
    void test_06() {
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> subtaskService.create(
                        TASK_ID,
                        new SubtaskRequest("Subtask test", "Description"),
                        EMAIL
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verify(taskRepository, never())
                .save(any(Task.class));

        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject subtask creation when parent task is not found")
    void test_07() {
        mockAuthenticatedUser();

        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                TaskNotFoundException.class,
                () -> subtaskService.create(
                        TASK_ID,
                        new SubtaskRequest("Subtask test", "Description"),
                        EMAIL
                )
        );

        verify(taskRepository, never())
                .save(any(Task.class));

        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should reject creating a subtask inside another subtask")
    void test_08() {
        Task existingSubtask = new Task(
                "Existing subtask",
                "Description"
        );

        ReflectionTestUtils.setField(existingSubtask, "id", 300L);
        parentTask.addSubtask(existingSubtask);

        mockAuthenticatedUser();

        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.of(existingSubtask));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> subtaskService.create(
                        TASK_ID,
                        new SubtaskRequest("Nested subtask", "Description"),
                        EMAIL
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(taskRepository, never())
                .save(any(Task.class));

        verifyNoInteractions(taskHistoryRepository);
    }

    @Test
    @DisplayName("Should keep parent task TODO when creating a subtask")
    void test_09() {
        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 205L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("Subtask test", "Description"),
                EMAIL
        );

        assertEquals(TaskStatus.TODO, parentTask.getStatus());
        assertEquals(TASK_ID, response.parentTaskId());

        verify(taskHistoryRepository, times(1))
                .save(any(TaskHistory.class));

        verify(taskHistoryRepository, never())
                .save(argThat(history ->
                        history.getAction() == TaskHistoryAction.REOPENED
                ));
    }

    @Test
    @DisplayName("Should keep parent task IN_PROGRESS when creating a subtask")
    void test_10() {
        parentTask.updatePlanning(
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                null,
                null
        );

        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.save(any(Task.class)))
                .thenAnswer(invocation -> {
                    Task savedTask = invocation.getArgument(0);
                    ReflectionTestUtils.setField(savedTask, "id", 206L);
                    return savedTask;
                });

        SubtaskResponse response = subtaskService.create(
                TASK_ID,
                new SubtaskRequest("Subtask test", "Description"),
                EMAIL
        );

        assertEquals(TaskStatus.IN_PROGRESS, parentTask.getStatus());
        assertEquals(TASK_ID, response.parentTaskId());

        verify(taskHistoryRepository, times(1))
                .save(any(TaskHistory.class));

        verify(taskHistoryRepository, never())
                .save(argThat(history ->
                        history.getAction() == TaskHistoryAction.REOPENED
                ));
    }
    @Test
    @DisplayName("Should list subtasks successfully")
    void test_11() {
        mockAuthenticatedUser();
        mockParentTask();

        Task subtask1 = new Task("Subtask 1", "Description 1");
        ReflectionTestUtils.setField(subtask1, "id", 201L);
        parentTask.addSubtask(subtask1);

        Task subtask2 = new Task("Subtask 2", "Description 2");
        ReflectionTestUtils.setField(subtask2, "id", 202L);
        parentTask.addSubtask(subtask2);

        Pageable pageable = PageRequest.of(0, 10);

        Page<Task> taskPage = new PageImpl<>(
                List.of(subtask1, subtask2),
                pageable,
                2
        );

        when(taskRepository.findAllByParentTaskId(TASK_ID, pageable))
                .thenReturn(taskPage);

        Page<SubtaskResponse> response = subtaskService.findAll(
                TASK_ID,
                EMAIL,
                pageable
        );

        assertEquals(2, response.getTotalElements());
        assertEquals(2, response.getContent().size());

        assertEquals(201L, response.getContent().get(0).id());
        assertEquals("Subtask 1", response.getContent().get(0).title());

        assertEquals(202L, response.getContent().get(1).id());
        assertEquals("Subtask 2", response.getContent().get(1).title());

        verify(taskRepository).findAllByParentTaskId(TASK_ID, pageable);
    }
    @Test
    @DisplayName("Should return an empty page when parent has no subtasks")
    void test_12() {
        mockAuthenticatedUser();
        mockParentTask();

        Pageable pageable = PageRequest.of(0, 10);

        when(taskRepository.findAllByParentTaskId(TASK_ID, pageable))
                .thenReturn(new PageImpl<>(Collections.emptyList(), pageable, 0));

        Page<SubtaskResponse> response = subtaskService.findAll(
                TASK_ID,
                EMAIL,
                pageable
        );

        assertTrue(response.isEmpty());
        assertEquals(0, response.getTotalElements());

        verify(taskRepository).findAllByParentTaskId(TASK_ID, pageable);
    }
    @Test
    @DisplayName("Should reject subtask listing when authenticated user is not found")
    void test_13() {
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        Pageable pageable = PageRequest.of(0, 10);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> subtaskService.findAll(TASK_ID, EMAIL, pageable)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());

        verifyNoInteractions(taskRepository);
    }
    @Test
    @DisplayName("Should reject subtask listing when parent task is not found")
    void test_14() {
        mockAuthenticatedUser();

        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.empty());

        Pageable pageable = PageRequest.of(0, 10);

        assertThrows(
                TaskNotFoundException.class,
                () -> subtaskService.findAll(TASK_ID, EMAIL, pageable)
        );

        verify(taskRepository, never())
                .findAllByParentTaskId(anyLong(), any(Pageable.class));
    }
    @Test
    @DisplayName("Should reject listing subtasks of another subtask")
    void test_15() {
        Task existingSubtask = new Task("Existing subtask", "Description");
        ReflectionTestUtils.setField(existingSubtask, "id", 300L);

        parentTask.addSubtask(existingSubtask);

        mockAuthenticatedUser();

        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.of(existingSubtask));

        Pageable pageable = PageRequest.of(0, 10);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> subtaskService.findAll(TASK_ID, EMAIL, pageable)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(taskRepository, never())
                .findAllByParentTaskId(anyLong(), any(Pageable.class));
    }
    @Test
    @DisplayName("Should update subtask details and register history")
    void test_16() {
        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 301L;

        Task subtask = new Task("Old title", "Old description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);
        subtask.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.LOW,
                java.time.LocalDate.of(2026, 12, 10),
                null
        );

        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(userRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(assignee));

        when(projectMemberRepository.existsByProjectIdAndUserId(
                PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(true);

        when(taskRepository.existsByParentTaskIdAndStatusNotIn(
                eq(TASK_ID),
                anyCollection()
        )).thenReturn(true);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                null,
                TaskPriority.HIGH,
                java.time.LocalDate.of(2026, 12, 20),
                ASSIGNEE_ID
        );

        SubtaskResponse response = subtaskService.update(
                TASK_ID,
                subtaskId,
                request,
                EMAIL
        );

        assertEquals("Updated title", response.title());
        assertEquals("Updated description", response.description());
        assertEquals(TaskStatus.TODO, response.status());
        assertEquals(TaskPriority.HIGH, response.priority());
        assertEquals(
                java.time.LocalDate.of(2026, 12, 20),
                response.dueDate()
        );
        assertEquals(ASSIGNEE_ID, response.assigneeId());
        assertEquals(TASK_ID, response.parentTaskId());

        assertEquals(TaskStatus.TODO, parentTask.getStatus());

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(5)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        assertTrue(histories.stream().anyMatch(history ->
                history.getFieldName().equals("title")
                        && history.getAction() == TaskHistoryAction.UPDATED));

        assertTrue(histories.stream().anyMatch(history ->
                history.getFieldName().equals("description")
                        && history.getAction() == TaskHistoryAction.UPDATED));

        assertTrue(histories.stream().anyMatch(history ->
                history.getFieldName().equals("priority")
                        && history.getAction() == TaskHistoryAction.UPDATED));

        assertTrue(histories.stream().anyMatch(history ->
                history.getFieldName().equals("dueDate")
                        && history.getAction() == TaskHistoryAction.UPDATED));

        assertTrue(histories.stream().anyMatch(history ->
                history.getFieldName().equals("assignee")
                        && history.getAction() == TaskHistoryAction.ASSIGNED));

        verify(projectMemberRepository)
                .existsByProjectIdAndUserId(PROJECT_ID, ASSIGNEE_ID);
    }
    @Test
    @DisplayName("Should complete parent task when all subtasks are resolved")
    void test_17() {
        parentTask.updatePlanning(
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                null,
                null
        );

        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 302L;

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);
        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(taskRepository.existsByParentTaskIdAndStatusNotIn(
                eq(TASK_ID),
                anyCollection()
        )).thenReturn(false);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Subtask",
                "Description",
                TaskStatus.DONE,
                null,
                null,
                null
        );

        SubtaskResponse response = subtaskService.update(
                TASK_ID,
                subtaskId,
                request,
                EMAIL
        );

        assertEquals(TaskStatus.DONE, response.status());
        assertEquals(TaskStatus.DONE, parentTask.getStatus());

        assertNotNull(subtask.getCompletedAt());
        assertNotNull(parentTask.getCompletedAt());

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(2)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == subtask
                        && history.getAction() == TaskHistoryAction.COMPLETED
                        && history.getOldValue().equals("TODO")
                        && history.getNewValue().equals("DONE")
        ));

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == parentTask
                        && history.getAction() == TaskHistoryAction.COMPLETED
                        && history.getOldValue().equals("IN_PROGRESS")
                        && history.getNewValue().equals("DONE")
        ));
    }
    @Test
    @DisplayName("Should reopen parent task when a completed subtask is reopened")
    void test_18() {
        mockAuthenticatedUser();
        mockParentTask();

        parentTask.completed();

        Long subtaskId = 303L;

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);
        subtask.completed();

        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(taskRepository.existsByParentTaskIdAndStatusNotIn(
                eq(TASK_ID),
                anyCollection()
        )).thenReturn(true);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Subtask",
                "Description",
                TaskStatus.TODO,
                null,
                null,
                null
        );

        SubtaskResponse response = subtaskService.update(
                TASK_ID,
                subtaskId,
                request,
                EMAIL
        );

        assertEquals(TaskStatus.TODO, response.status());
        assertEquals(TaskStatus.TODO, parentTask.getStatus());

        assertNull(subtask.getCompletedAt());
        assertNull(parentTask.getCompletedAt());

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(2)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == subtask
                        && history.getAction() == TaskHistoryAction.REOPENED
                        && history.getOldValue().equals("DONE")
                        && history.getNewValue().equals("TODO")
        ));

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == parentTask
                        && history.getAction() == TaskHistoryAction.REOPENED
                        && history.getOldValue().equals("DONE")
                        && history.getNewValue().equals("TODO")
        ));
    }
    @Test
    @DisplayName("Should complete parent task when subtask is canceled")
    void test_19() {
        mockAuthenticatedUser();
        mockParentTask();

        parentTask.updatePlanning(
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM,
                null,
                null
        );

        Long subtaskId = 304L;

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);

        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(taskRepository.existsByParentTaskIdAndStatusNotIn(
                eq(TASK_ID),
                anyCollection()
        )).thenReturn(false);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Subtask",
                "Description",
                TaskStatus.CANCELED,
                null,
                null,
                null
        );

        SubtaskResponse response = subtaskService.update(
                TASK_ID,
                subtaskId,
                request,
                EMAIL
        );

        assertEquals(TaskStatus.CANCELED, response.status());
        assertEquals(TaskStatus.DONE, parentTask.getStatus());

        assertNull(subtask.getCompletedAt());
        assertNotNull(parentTask.getCompletedAt());

        ArgumentCaptor<TaskHistory> captor =
                ArgumentCaptor.forClass(TaskHistory.class);

        verify(taskHistoryRepository, times(2)).save(captor.capture());

        List<TaskHistory> histories = captor.getAllValues();

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == subtask
                        && history.getAction() == TaskHistoryAction.CANCELED
                        && history.getOldValue().equals("TODO")
                        && history.getNewValue().equals("CANCELED")
        ));

        assertTrue(histories.stream().anyMatch(history ->
                history.getTask() == parentTask
                        && history.getAction() == TaskHistoryAction.COMPLETED
                        && history.getOldValue().equals("IN_PROGRESS")
                        && history.getNewValue().equals("DONE")
        ));
    }
    @Test
    @DisplayName("Should not update a subtask that belongs to another parent task")
    void test_20() {
        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 305L;
        Long anotherParentId = 200L;

        Task anotherParent = new Task("Another parent", "Description");
        ReflectionTestUtils.setField(anotherParent, "id", anotherParentId);
        anotherParent.assignTo(project);
        anotherParent.setCreatedBy(user);

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);

        anotherParent.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                null,
                null,
                null
        );

        assertThrows(TaskNotFoundException.class, () ->
                subtaskService.update(TASK_ID, subtaskId, request, EMAIL)
        );

        assertEquals("Subtask", subtask.getTitle());
        assertEquals(TaskStatus.TODO, subtask.getStatus());

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should not update subtask when assignee does not exist")
    void test_21() {
        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 306L;
        Long invalidAssigneeId = 999L;

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);

        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(userRepository.findById(invalidAssigneeId))
                .thenReturn(Optional.empty());

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                null,
                null,
                null,
                invalidAssigneeId
        );

        assertThrows(ResponseStatusException.class, () ->
                subtaskService.update(TASK_ID, subtaskId, request, EMAIL)
        );

        assertEquals("Subtask", subtask.getTitle());
        assertNull(subtask.getAssignee());

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should not assign subtask to a user who is not a project member")
    void test_22() {
        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 307L;

        Task subtask = new Task("Subtask", "Description");
        ReflectionTestUtils.setField(subtask, "id", subtaskId);
        subtask.assignTo(project);
        subtask.setCreatedBy(user);

        parentTask.addSubtask(subtask);

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(userRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(assignee));

        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(false);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                null,
                null,
                null,
                ASSIGNEE_ID
        );

        assertThrows(ResponseStatusException.class, () ->
                subtaskService.update(TASK_ID, subtaskId, request, EMAIL)
        );

        assertEquals("Subtask", subtask.getTitle());
        assertNull(subtask.getAssignee());

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should not update subtask when authenticated user does not exist")
    void test_23() {
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                null,
                null,
                null
        );

        assertThrows(ResponseStatusException.class, () ->
                subtaskService.update(TASK_ID, 308L, request, EMAIL)
        );

        verify(taskRepository, never())
                .findByIdAndProjectMemberUserId(anyLong(), anyLong());

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should not update subtask when parent task is not found")
    void test_24() {
        mockAuthenticatedUser();

        when(taskRepository.findByIdAndProjectMemberUserId(TASK_ID, USER_ID))
                .thenReturn(Optional.empty());

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                null,
                null,
                null
        );

        assertThrows(TaskNotFoundException.class, () ->
                subtaskService.update(TASK_ID, 309L, request, EMAIL)
        );

        verify(taskRepository, never())
                .findByIdAndProjectMemberUserId(309L, USER_ID);

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }
    @Test
    @DisplayName("Should not update subtask when subtask is not found")
    void test_25() {
        mockAuthenticatedUser();
        mockParentTask();

        Long subtaskId = 310L;

        when(taskRepository.findByIdAndProjectMemberUserId(subtaskId, USER_ID))
                .thenReturn(Optional.empty());

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated title",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                null,
                null,
                null
        );

        assertThrows(TaskNotFoundException.class, () ->
                subtaskService.update(TASK_ID, subtaskId, request, EMAIL)
        );

        verify(taskHistoryRepository, never()).save(any(TaskHistory.class));
    }

    @Test
    @DisplayName("Should preserve canceled parent status when updating a subtask")
    void test_26() {
        parentTask.cancel();

        Task subtask = new Task("Subtask", "Description");
        subtask.assignTo(project);
        subtask.setCreatedBy(user);
        parentTask.addSubtask(subtask);

        ReflectionTestUtils.setField(subtask, "id", 200L);

        SubtaskUpdateRequest request = new SubtaskUpdateRequest(
                "Updated subtask",
                "Updated description",
                null,
                null,
                null,
                ASSIGNEE_ID
        );

        mockAuthenticatedUser();
        mockParentTask();

        when(taskRepository.findByIdAndProjectMemberUserId(200L, USER_ID))
                .thenReturn(Optional.of(subtask));

        when(userRepository.findById(ASSIGNEE_ID))
                .thenReturn(Optional.of(assignee));

        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, ASSIGNEE_ID))
                .thenReturn(true);

        when(taskRepository.existsByParentTaskIdAndStatusNotIn(
                TASK_ID,
                List.of(TaskStatus.DONE, TaskStatus.CANCELED)
        )).thenReturn(false);

        SubtaskResponse response = subtaskService.update(
                TASK_ID,
                200L,
                request,
                EMAIL
        );

        assertEquals(TaskStatus.CANCELED, parentTask.getStatus());
        assertEquals("Updated subtask", response.title());

        verify(taskHistoryRepository, never()).save(argThat(history ->
                history.getTask() != null
                        && history.getTask().getId().equals(TASK_ID)
                        && ("COMPLETED".equals(history.getAction().name())
                        || "REOPENED".equals(history.getAction().name()))
        ));
    }

}
