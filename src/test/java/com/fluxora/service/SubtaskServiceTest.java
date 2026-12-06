package com.fluxora.service;

import com.fluxora.dto.SubtaskRequest;
import com.fluxora.dto.SubtaskResponse;
import com.fluxora.entity.*;
import com.fluxora.enums.ProjectRole;
import com.fluxora.enums.TaskHistoryAction;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.exception.TaskNotFoundException;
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
}
