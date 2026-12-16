package com.fluxora.controller;

import com.fluxora.config.JwtAuthenticationFilter;
import com.fluxora.dto.response.TaskStatisticsResponse;
import com.fluxora.entity.Task;
import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import com.fluxora.entity.User;
import com.fluxora.exception.TaskNotFoundException;
import com.fluxora.service.CategoryService;
import com.fluxora.service.ProjectService;
import com.fluxora.service.TaskService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@AutoConfigureMockMvc(addFilters = false)
class TaskControllerTest {

    private static final String EMAIL = "test@fluxora.com";
    private static final Long PROJECT_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private ProjectService projectService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private UsernamePasswordAuthenticationToken authentication(){
        return new UsernamePasswordAuthenticationToken(EMAIL, "password");
    }
    private Task createTask(String title, String description) {
        Task task = new Task(title, description);

        User creator = new User(
                "Test User",
                EMAIL,
                "hashedPassword"
        );

        task.setCreatedBy(creator);

        return task;
    }

    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("It must create a task and return 201 Created.")
    void test_01() throws Exception{
        Task task = createTask("Study java", "Practice tests");

        when(taskService.create(
                eq(PROJECT_ID),
                eq("Study java"),
                eq("Practice tests"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(EMAIL))).thenReturn(task);

        mockMvc.perform(post("/api/projects/{projectId}/tasks", PROJECT_ID)
                .principal(authentication())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                                {
                                  "title": "Study java",
                                  "description": "Practice tests"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Study java"))
                .andExpect(jsonPath("$.description").value("Practice tests"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        verify(taskService).create(
                PROJECT_ID,
                "Study java",
                "Practice tests",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should list tasks and return 200 OK")
    void test_02() throws Exception{

        when(taskService.findAll(
                eq(PROJECT_ID),
                eq(EMAIL),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class)
                ))
                .thenAnswer(invocation -> {Pageable pageable = invocation.getArgument(7);
                    return new PageImpl<>(
                            List.of(
                                    createTask("Study java", null),
                                    createTask("Practice spring", null)
                            ),
                            pageable,
                            2
                    );
                });
        mockMvc.perform(get("/api/projects/{projectId}/tasks", PROJECT_ID)
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Study java"))
                .andExpect(jsonPath("$.content[1].title").value("Practice spring"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(10));

        verify(taskService).findAll(
                eq(PROJECT_ID),
                eq(EMAIL),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class));
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("view an existing task")
    void test_03() throws Exception{
        when(taskService.findById(1L, EMAIL)).thenReturn(createTask("Study java", null));

        mockMvc.perform(get("/api/tasks/1")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Study java"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        verify(taskService).findById(1L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 404 when the task does not exist.")
    void test_04() throws Exception{
        when(taskService.findById(99L, EMAIL)).thenThrow(new TaskNotFoundException(99L));

        mockMvc.perform(get("/api/tasks/99")
                        .principal(authentication()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());

        verify(taskService).findById(99L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Must reject a task with an empty title.")
    void test_05() throws Exception{
        mockMvc.perform(post("/api/projects/{projectId}/tasks", PROJECT_ID)
                .principal(authentication())
                .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "   ",
                                  "description": "description"
                                }
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("It should delete a task and return 204 No Content.")
    void test_06() throws Exception{
        doNothing().when(taskService).delete(1L, EMAIL);

        mockMvc.perform(delete("/api/tasks/1")
                        .principal(authentication()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(taskService).delete(1L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should update a task and return 200 OK")
    void test_07() throws Exception{
        Task task = createTask("Updated task", "Updated description");

        when(taskService.update(
                eq(1L),
                eq("Updated task"),
                eq("Updated description"),
                eq(TaskStatus.IN_PROGRESS),
                eq(TaskPriority.HIGH),
                isNull(),
                isNull(),
                eq(2L),
                eq(EMAIL)
        )).thenReturn(task);

        mockMvc.perform(put("/api/tasks/1")
                .principal(authentication())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "Updated task",
                      "description": "Updated description",
                      "status": "IN_PROGRESS",
                      "priority": "HIGH",
                      "assigneeId": 2
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated task"))
                .andExpect(jsonPath("$.description").value("Updated description"));

        verify(taskService).update(
                1L,
                "Updated task",
                "Updated description",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                null,
                null,
                2L,
                EMAIL
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should completed a task and return 200 OK")
    void test_08() throws Exception{
        Task task = createTask("Study java", "Practice tests");
        task.completed();

        when(taskService.complete(1L, EMAIL)).thenReturn(task);

        mockMvc.perform(patch("/api/tasks/1/complete")
                .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").exists());

        verify(taskService).complete(1L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should reopen a task and return 200 OK")
    void test_09() throws Exception{
        Task task = createTask("Study java", "Practice tests");
        task.reopen();

        when(taskService.reopen(1L, EMAIL)).thenReturn(task);

        mockMvc.perform(patch("/api/tasks/1/reopen")
                .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"));

        verify(taskService).reopen(1L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should cancel a task and return 200 OK")
    void test_10() throws Exception{
        Task task = createTask("Study java", "Practice tests");
        task.cancel();

        when(taskService.cancel(1L, EMAIL, null)).thenReturn(task);

        mockMvc.perform(patch("/api/tasks/1/cancel")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        verify(taskService).cancel(1L, EMAIL, null);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 404 when completing a nonexistent task")
    void test_11() throws Exception{
        when(taskService.complete(99L, EMAIL)).thenThrow(new TaskNotFoundException(99L));

        mockMvc.perform(patch("/api/tasks/99/complete")
                .principal(authentication()))
                .andExpect(status().isNotFound());

        verify(taskService).complete(99L, EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 404 when updating a nonexistent task")
    void test_12() throws Exception{
        when(taskService.update(

                eq(99L),
                eq("Updated task"),
                eq("Description"),
                eq(TaskStatus.TODO),
                eq(TaskPriority.MEDIUM),
                isNull(),
                isNull(),
                isNull(),
                eq(EMAIL)
        )).thenThrow(new TaskNotFoundException(99L));

        mockMvc.perform(put("/api/tasks/99")
                .principal(authentication())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "title": "Updated task",
                      "description": "Description",
                      "status": "TODO",
                      "priority": "MEDIUM"
                    }
                    """))
                .andExpect(status().isNotFound());

        verify(taskService).update(
                99L,
                "Updated task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                null,
                EMAIL
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should pass task filters to the service")
    void test_13() throws Exception{
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 31);

        Pageable pageable = PageRequest.of(0, 10, Sort.Direction.DESC, "createdAt");

        when(taskService.findAll(
                PROJECT_ID,
                EMAIL,
                TaskStatus.IN_PROGRESS,
                TaskPriority.URGENT,
                from,
                to,
                null,
                pageable
        )).thenReturn(new PageImpl<>(
                List.of(createTask("Filtered Task", null)),
                pageable,
                1));

        mockMvc.perform(get("/api/projects/{projectId}/tasks", PROJECT_ID)
                    .principal(authentication())
                    .param("status", "IN_PROGRESS")
                    .param("priority", "URGENT")
                    .param("dueDateFrom", "2026-10-01")
                    .param("dueDateTo", "2026-10-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Filtered Task"));

        verify(taskService).findAll(
                eq(PROJECT_ID),
                eq(EMAIL),
                eq(TaskStatus.IN_PROGRESS),
                eq(TaskPriority.URGENT),
                eq(from),
                eq(to),
                isNull(),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should pass categoryId filter to the service")
    void test_14() throws Exception {
        Long categoryId = 3L;

        when(taskService.findAll(
                eq(PROJECT_ID),
                eq(EMAIL),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(categoryId),
                any(Pageable.class)
        )).thenAnswer(invocation -> {
            Pageable receivedPageable = invocation.getArgument(7);
            return new PageImpl<>(
                    List.of(createTask("Task with java category", null)),
                    receivedPageable,
                    1);
        });
        mockMvc.perform(get("/api/projects/{projectId}/tasks", PROJECT_ID)
                    .principal(authentication())
                    .param("categoryId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Task with java category"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).findAll(
                eq(PROJECT_ID),
                eq(EMAIL),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(categoryId),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when page is negative")
    void test_15() throws Exception{
        mockMvc.perform(get("/api/projects/{projectId/tasks", PROJECT_ID)
                    .principal(authentication())
                    .param("page", "-1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when page is size zero")
    void test_16() throws Exception{
        mockMvc.perform(get("/api/projects/{projectId/tasks", PROJECT_ID)
                        .principal(authentication())
                        .param("page", "0"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when page size is negative")
    void test_17() throws Exception{
        mockMvc.perform(get("/api/projects/{projectId/tasks", PROJECT_ID)
                        .principal(authentication())
                        .param("size", "-1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when sort field is invalid")
    void test_18() throws Exception{
        mockMvc.perform(get("/api/projects/{projectId/tasks", PROJECT_ID)
                        .principal(authentication())
                        .param("sortBy", "Invalid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return 400 when sort direction is invalid")
    void test_19() throws Exception{
        mockMvc.perform(get("/api/projects/{projectId/tasks", PROJECT_ID)
                        .principal(authentication())
                        .param("direction", "Invalid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(taskService);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return overdue tasks")
    void test_20() throws Exception{
        Page<Task> page = new PageImpl<>(
                List.of(createTask("Overdue task", null)),
                PageRequest.of(0,10),
                1
        );
        when(taskService.findOverdueTasks(
                eq(EMAIL),
                any(Pageable.class)
        )).thenReturn(page);

        mockMvc.perform(get("/api/tasks/overdue")
                    .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Overdue task"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).findOverdueTasks(
                eq(EMAIL),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return an empty page when there are no overdue tasks")
    void test_21() throws Exception{
        when(taskService.findOverdueTasks(
                eq(EMAIL),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/tasks/overdue")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(taskService).findOverdueTasks(
                eq(EMAIL),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return tasks due today")
    void test_22() throws Exception{
        Page<Task> page = new PageImpl<>(
                List.of(createTask("Task due today", null)),
                PageRequest.of(0,10),
                1
        );
        when(taskService.findTasksDueDate(
                eq(EMAIL),
                any(Pageable.class)
        )).thenReturn(page);

        mockMvc.perform(get("/api/tasks/due-today")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Task due today"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).findTasksDueDate(
                eq(EMAIL),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return an empty page when there are no task due date")
    void test_23() throws Exception{
        when(taskService.findTasksDueDate(
                eq(EMAIL),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/tasks/due-today")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(taskService).findTasksDueDate(
                eq(EMAIL),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return upcoming tasks using the default period")
    void test_24() throws Exception{
        Page<Task> page = new PageImpl<>(
                List.of(createTask("Upcoming task", null)),
                PageRequest.of(0,10),
                1
        );
        when(taskService.findUpComingTask(
                eq(EMAIL),
                eq(7),
                any(Pageable.class)
        )).thenReturn(page);

        mockMvc.perform(get("/api/tasks/upcoming")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Upcoming task"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).findUpComingTask(
                eq(EMAIL),
                eq(7),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return upcoming tasks using a custom period")
    void test_25() throws Exception{
        Page<Task> page = new PageImpl<>(
                List.of(createTask("Upcoming task", null)),
                PageRequest.of(0,10),
                1
        );
        when(taskService.findUpComingTask(
                eq(EMAIL),
                eq(14),
                any(Pageable.class)
        )).thenReturn(page);

        mockMvc.perform(get("/api/tasks/upcoming")
                        .param("days", "14")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Upcoming task"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(taskService).findUpComingTask(
                eq(EMAIL),
                eq(14),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return an empty page when there are no upcoming tasks")
    void test_26() throws Exception{
        when(taskService.findUpComingTask(
                eq(EMAIL),
                eq(7),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/tasks/upcoming")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(taskService).findUpComingTask(
                eq(EMAIL),
                eq(7),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should preserver pagination parameters")
    void test_27() throws Exception{
        when(taskService.findUpComingTask(
                eq(EMAIL),
                eq(7),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        mockMvc.perform(get("/api/tasks/upcoming")
                        .param("page", "1")
                        .param("size", "5")
                        .principal(authentication()))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(taskService).findUpComingTask(
                eq(EMAIL),
                eq(7),
                pageableCaptor.capture()
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return bad request when days is zero")
    void test_28() throws Exception{
        when(taskService.findUpComingTask(
                eq(EMAIL),
                eq(0),
                any(Pageable.class)
        )).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Days must be greater than zero"));

        mockMvc.perform(get("/api/tasks/upcoming")
                        .param("days", "0")
                        .principal(authentication()))
                .andExpect(status().isBadRequest());

        verify(taskService).findUpComingTask(
                eq(EMAIL),
                eq(0),
                any(Pageable.class)
        );
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return task statistics")
    void test_29() throws Exception{
        TaskStatisticsResponse statistics = new TaskStatisticsResponse(
                18,
                5,
                3,
                8,
                2,
                3);
        when(taskService.findTaskStatistics(EMAIL)).thenReturn(statistics);

        mockMvc.perform(get("/api/tasks/statistics")
                    .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(18))
                .andExpect(jsonPath("$.pendingTasks").value(5))
                .andExpect(jsonPath("$.inProgressTasks").value(3))
                .andExpect(jsonPath("$.completedTasks").value(8))
                .andExpect(jsonPath("$.canceledTasks").value(2))
                .andExpect(jsonPath("$.overdueTasks").value(3));

        verify(taskService).findTaskStatistics(EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("Should return zero statistics when there are no tasks")
    void test_30() throws Exception{
        TaskStatisticsResponse statistics = new TaskStatisticsResponse(
                0,
                0,
                0,
                0,
                0,
                0);
        when(taskService.findTaskStatistics(EMAIL)).thenReturn(statistics);

        mockMvc.perform(get("/api/tasks/statistics")
                        .principal(authentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(0))
                .andExpect(jsonPath("$.pendingTasks").value(0))
                .andExpect(jsonPath("$.inProgressTasks").value(0))
                .andExpect(jsonPath("$.completedTasks").value(0))
                .andExpect(jsonPath("$.canceledTasks").value(0))
                .andExpect(jsonPath("$.overdueTasks").value(0));

        verify(taskService).findTaskStatistics(EMAIL);
    }
    @Test
    @WithMockUser(username = EMAIL)
    @DisplayName("It must create a task with the provided assignee")
    void test_31() throws Exception {
        Task task = createTask("Study java", "Practice tests");

        when(taskService.create(
                eq(PROJECT_ID),
                eq("Study java"),
                eq("Practice tests"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(2L),
                isNull(),
                isNull(),
                eq(EMAIL)
        )).thenReturn(task);

        mockMvc.perform(post("/api/projects/{projectId}/tasks", PROJECT_ID)
                        .principal(authentication())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "title": "Study java",
                              "description": "Practice tests",
                              "assigneeId": 2
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Study java"));

        verify(taskService).create(
                PROJECT_ID,
                "Study java",
                "Practice tests",
                null,
                null,
                null,
                null,
                2L,
                null,
                null,
                EMAIL
        );
    }
}
