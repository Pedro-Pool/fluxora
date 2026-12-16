package com.fluxora.controller;

import com.fluxora.dto.request.RecurrenceRequest;
import com.fluxora.dto.request.SubtaskRequest;
import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.*;
import com.fluxora.service.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TaskAuthorizationIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private RecurrenceSeriesHistoryRepository recurrenceSeriesHistoryRepository;

    @MockitoSpyBean
    private TaskHistoryRepository taskHistoryRepository;

    @Autowired
    private SubtaskService subtaskService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private RecurrenceSeriesRepository recurrenceSeriesRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User userA;
    private User userB;
    private User userC;
    private Project projectA;
    private Project projectB;
    private Task taskA;
    private Task taskB;
    private Category categoryA;
    private String tokenA;
    private String tokenB;
    private String tokenC;

    @BeforeEach
    void setUp() {
        userA = userService.register("User A", "userA" + UUID.randomUUID() + "@email.com", "passwordUserA");
        userB = userService.register("User B", "userB" + UUID.randomUUID() + "@email.com", "passwordUserB");
        userC = userService.register("User C", "userC" + UUID.randomUUID() + "@email.com", "passwordUserC");

        projectA = projectService.create("Project A", "Project A description", userA.getEmail());
        projectB = projectService.create("Project B", "Project B description", userB.getEmail());

        categoryA = categoryService.create("Backend", userA.getEmail());

        tokenA = jwtService.generateToken(userA.getEmail());
        tokenB = jwtService.generateToken(userB.getEmail());
        tokenC = jwtService.generateToken(userC.getEmail());

        taskA = taskService.create(
                projectA.getId(),
                "Task private A",
                "test",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                userA.getId(),
                null,
                null,
                userA.getEmail());

        taskB = taskService.create(
                projectB.getId(),
                "Task private B",
                "test",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                userB.getId(),
                null,
                null,
                userB.getEmail());

        projectMemberRepository.save(new ProjectMember(projectA, userC, ProjectRole.MEMBER));
    }

    @AfterEach
    void tearDown() {

        recurrenceSeriesHistoryRepository.deleteAll();

        if (userA != null && userA.getId() != null) {
            taskHistoryRepository.deleteAllByUserId(userA.getId());
        }

        if (userB != null && userB.getId() != null) {
            taskHistoryRepository.deleteAllByUserId(userB.getId());
        }

        if (userC != null && userC.getId() != null) {
            taskHistoryRepository.deleteAllByUserId(userC.getId());
        }

        if (projectA != null && projectA.getId() != null) {
            taskRepository.deleteAll(
                    taskRepository.findAllByProjectId(projectA.getId())
            );
        }

        if (projectB != null && projectB.getId() != null) {
            taskRepository.deleteAll(
                    taskRepository.findAllByProjectId(projectB.getId())
            );
        }

        if (categoryA != null && categoryA.getId() != null) {
            categoryRepository.deleteById(categoryA.getId());
        }
        if (userB != null && userB.getId() != null) {
            categoryRepository.deleteAll(categoryRepository.findAllByUserId(userB.getId()));
        }

        if (projectA != null && projectA.getId() != null) {
            projectMemberRepository.deleteAll(
                    projectMemberRepository.findByProjectId(projectA.getId())
            );
            projectRepository.deleteById(projectA.getId());
        }

        if (projectB != null && projectB.getId() != null) {
            projectMemberRepository.deleteAll(
                    projectMemberRepository.findByProjectId(projectB.getId())
            );
            projectRepository.deleteById(projectB.getId());
        }

        if (projectA != null && projectA.getId() != null) {
            projectRepository.deleteById(projectA.getId());
        }
        if (projectB != null && projectB.getId() != null) {
            projectRepository.deleteById(projectB.getId());
        }

        if (userA != null && userA.getId() != null) {
            userRepository.delete(userA);
        }
        if (userB != null && userB.getId() != null) {
            userRepository.delete(userB);
        }
        if (userC != null && userC.getId() != null) {
            userRepository.delete(userC);
        }
    }

    private void addCategoryToTask(Long taskId, Category category) {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            Task task = taskRepository.findById(taskId)
                    .orElseThrow();

            task.addCategory(category);
            taskRepository.save(task);
        });
    }
    private Set<Long> getTaskCategoryIds(Long taskId) {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        return transactionTemplate.execute(status -> {
            Task task = taskRepository.findById(taskId)
                    .orElseThrow();

            return task.getCategories().stream()
                    .map(Category::getId)
                    .collect(java.util.stream.Collectors.toSet());
        });
    }

    private List<Task> createThreeDailyOccurrences() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task first = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Original description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                LocalTime.of(9, 0),
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        RecurrenceSeries series = first.getRecurrenceSeries();

        Task second = createRecurrenceOccurrence(
                series, userA,
                "Recurring task", "Original description",
                startDate.plusDays(1), LocalTime.of(9, 0), 2
        );

        Task third = createRecurrenceOccurrence(
                series, userA,
                "Recurring task", "Original description",
                startDate.plusDays(2), LocalTime.of(9, 0), 3
        );

        return List.of(first, second, third);
    }

    private Task createRecurrenceOccurrence(
            RecurrenceSeries series,
            User creator,
            String title,
            String description,
            LocalDate dueDate,
            LocalTime dueTime,
            Integer sequence
    ) {
        Task task = new Task(title, description);
        task.assignTo(series.getProject());
        task.setCreatedBy(creator);
        task.updateTimezone(series.getTimezone());
        task.updatePlanning(
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                dueDate,
                dueTime
        );
        task.associateWithRecurrenceSeries(series, sequence);

        return taskRepository.save(task);
    }

    @Test
    @DisplayName("The user should only see their own tasks")
    void test_01() throws Exception {
        mockMvc.perform(get("/api/projects/{projectId}/tasks", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/projects/{projectId}/tasks", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title")
                        .value("Task private A"));
    }

    @Test
    @DisplayName("A user cannot read another user's task.")
    void test_02() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("It is not possible to update another user's task")
    void test_03() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "title": "Attempted change",
                              "description": "She should not be saved"
                            }
                            """))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A user cannot complete another user's task.")
    void test_04() throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/complete", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("The user cannot open another user's task")
    void test_05() throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/reopen", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A user cannot delete another user's task")
    void test_06() throws Exception {
        mockMvc.perform(delete("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        assertTrue(taskRepository.findByIdAndProjectMemberUserId(taskA.getId(), userA.getId()).isPresent());
    }

    @Test
    @DisplayName("A user cannot cancel another user's task")
    void test_07() throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/cancel", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        assertTrue(taskRepository.findByIdAndProjectMemberUserId(taskA.getId(), userA.getId()).isPresent());
    }

    @Test
    @DisplayName("A request without a token must return 401")
    void test_08() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}", taskA.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A request with an invalid token must return 401")
    void test_09() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A user should associate a category with their own task")
    void test_10() throws Exception {
        mockMvc.perform(put("/api/tasks/{taskId}/categories/{categoryId}",
                        taskA.getId(),
                        categoryA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        Integer associationCount = jdbcTemplate.queryForObject(
                """
                    
                    SELECT COUNT(*)
                    FROM task_categories
                    WHERE task_id = ? AND category_id = ?
                    """,
                Integer.class,
                taskA.getId(),
                categoryA.getId()
        );
        assertEquals(1, associationCount);
    }
    @Test
    @DisplayName("A user not associate another user's category with their task")
    void test_11() throws Exception{
        mockMvc.perform(put("/api/tasks/{taskId}/categories/{categoryId}",
                    taskB.getId(),
                    categoryA.getId())
                    .header(HttpHeaders.AUTHORIZATION,
                            "Bearer "+ tokenB))
                .andExpect(status().isNotFound());

        Integer associationCount = jdbcTemplate.queryForObject(
                        """
                    SELECT COUNT(*)
                    FROM task_categories
                    WHERE task_id = ? AND category_id = ?
                    """,
                Integer.class,
                taskB.getId(),
                categoryA.getId()
        );

    assertEquals(0, associationCount);
    }
    @Test
    @DisplayName("Removing a category from a task should preserve both entity ies")
    void test_12() throws Exception{
        mockMvc.perform(put("/api/tasks/{taskId}/categories/{categoryId}",
                    taskA.getId(),
                    categoryA.getId())
                    .header(HttpHeaders.
                                AUTHORIZATION,
                            "Bearer "+ tokenA))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/tasks/{taskId}/categories/{categoryId}",
                        taskA.getId(),
                        categoryA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer "+ tokenA))
                .andExpect(status().isNoContent());

        Integer associationCount = jdbcTemplate.queryForObject(
                """
                    SELECT COUNT(*)
                    FROM task_categories
                    WHERE task_id = ? AND category_id = ?
                    """,
                Integer.class,
                taskA.getId(),
                categoryA.getId()
        );

        assertEquals(0, associationCount);

        assertTrue(taskRepository.existsById(taskA.getId()));
        assertTrue(categoryRepository.existsById(categoryA.getId()));
    }
    @Test
    @DisplayName("Deleting  an associated category should preserve the task and remove associations")
    void test_13() throws Exception{
        mockMvc.perform(put("/api/tasks/{taskId}/categories/{categoryId}",
                        taskA.getId(),
                        categoryA .getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer "+ tokenA))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/categories/{id}",
                        categoryA .getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer "+ tokenA))
                .andExpect(status().isNoContent());

        assertFalse(categoryRepository.existsById(categoryA.getId()));
        assertTrue(taskRepository.existsById(taskA.getId(
                        )));
                        Integer associationCount =
                        jdbcTemplate.
                        queryForObject(
                """
                    SELECT COUNT(*)
                    FROM task_categories
                   WHERE category_id = ?
                   """,
                Integer.class,
                categoryA .getId()
        );
        assertEquals(0, associationCount);
    }
    @Test
    @DisplayName("A user should not delete another user's category")
    void test_14() throws Exception{
        mockMvc .perform(delete("/api/categories/{id}",
                        categoryA.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer "+ tokenB))
                .andExpect(status().isNotFound());

        assertTrue(categoryRepository.existsById(categoryA.getId()));
    }
    @Test
    @DisplayName("A user should not rename another user's category")
    void test_15() throws Exception{
        mockMvc.perform(put("/api/categories/{id}", categoryA.getId())
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB
                        )
                        .contentType(
                                MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "name": "Renamed by B"
                    }
                    """))
                .andExpect(status().isNotFound()

    );

        Category category = categoryRepository
                .findById(categoryA.getId())
                . orElseThrow();

        assertEquals("Backend", category.getName());
    }
    @Test
    @DisplayName("A user should not create categories with duplicate names")
    void test_16() throws Exception{
        mockMvc.perform(post("/api/categories")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenA
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "name": "Backend"
                    }
                    """))
                .andExpect(
                        status().isConflict());

        Integer categoryCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM categories
                WHERE user_id = ? AND name = ?
                """,
                Integer.class,
                userA.getId(),
                "Backend"
        );

        assertEquals(1, categoryCount);
    }
    @Test
    @DisplayName("Different users should be allowed to create categories with same name")
    void test_17() throws Exception{
        mockMvc.perform(post("/api/categories")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tokenB
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "name":
                        "Backend"
                    }
                    """)
                        )
                .andExpect(
                        status().isCreated());

        Integer categoryCount = jdbcTemplate.queryForObject(
                """
                    SELECT COUNT(*)
                    FROM categories
                    WHERE name = ?
                    AND user_id = ?
                    """,
                Integer.class,
                "Backend",
                userB.getId()
        );
        assertEquals(1, categoryCount);
    }
    @Test
    @DisplayName("Should assign a task to a project member")
    void test_18() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Task private A",
                        "description": "test",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "assigneeId": %d
                    }
                    """.formatted(userC.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(userC.getId()))
                .andExpect(jsonPath("$.assigneeName").value("User C"))
                .andExpect(jsonPath("$.assigneeEmail").value(userC.getEmail()));
    }
    @Test
    @DisplayName("Should not assign a task to a user who is not a project member")
    void test_19() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Task private A",
                        "description": "test",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "assigneeId": %d
                    }
                    """.formatted(userB.getId())))
                .andExpect(status().isBadRequest());

        Task unchangedTask = taskRepository.findById(taskA.getId()).orElseThrow();

        assertEquals(userA.getId(), unchangedTask.getAssignee().getId());
    }
    @Test
    @DisplayName("Should remove task assignee")
    void test_20() throws Exception {
        taskA.assignTo(userC);
        taskRepository.save(taskA);

        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Task private A",
                        "description": "test",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "assigneeId": null
                    }
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(userC.getId()));

        Task updatedTask = taskRepository.findById(taskA.getId()).orElseThrow();

        assertEquals(userC.getId(), updatedTask.getAssignee().getId());
    }
    @Test
    @DisplayName("Should create a task with an assigned project member")
    void test_21() throws Exception {
        mockMvc.perform(post("/api/projects/{projectId}/tasks", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Assigned task",
                        "description": "Task assigned during creation",
                        "status": "TODO",
                        "priority": "HIGH",
                        "assigneeId": %d
                    }
                    """.formatted(userC.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Assigned task"))
                .andExpect(jsonPath("$.assigneeId").value(userC.getId()))
                .andExpect(jsonPath("$.assigneeName").value("User C"))
                .andExpect(jsonPath("$.assigneeEmail").value(userC.getEmail()))
                .andExpect(jsonPath("$.createdById").value(userA.getId()))
                .andExpect(jsonPath("$.createdByEmail").value(userA.getEmail()));
    }
    @Test
    @DisplayName("Should not allow changing task creator through update")
    void test_22() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Task private A",
                        "description": "test",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "createdById": %d
                    }
                    """.formatted(userB.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdById").value(userA.getId()))
                .andExpect(jsonPath("$.createdByEmail").value(userA.getEmail()));

        Task updatedTask = taskRepository.findById(taskA.getId()).orElseThrow();

        assertEquals(userA.getId(), updatedTask.getCreatedBy().getId());
    }
    @Test
    @DisplayName("Should not assign a task to a nonexistent user")
    void test_23() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {
                        "title": "Task private A",
                        "description": "test",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "assigneeId": 999999
                    }
                    """))
                .andExpect(status().isNotFound());

        Task unchangedTask = taskRepository.findById(taskA.getId()).orElseThrow();

        assertEquals(userA.getId(), unchangedTask.getAssignee().getId());
    }
    @Test
    @DisplayName("Should persist history for all changed task fields after updating a task")
    void test_24() throws Exception {
        LocalDate newDueDate = LocalDate.of(2026, 12, 31);

        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Updated task title",
                            "description": "Updated description",
                            "status": "DONE",
                            "priority": "HIGH",
                            "dueDate": "%s",
                            "assigneeId": %d
                        }
                        """.formatted(newDueDate, userC.getId())))
                .andExpect(status().isOk());

        List<TaskHistory> histories =
                taskHistoryRepository.findAllByTaskId(taskA.getId(), Pageable.unpaged())
                        .getContent();

        assertEquals(7, histories.size());

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CREATED
                        && history.getFieldName() == null
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "title".equals(history.getFieldName())
                        && "Task private A".equals(history.getOldValue())
                        && "Updated task title".equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "description".equals(history.getFieldName())
                        && "test".equals(history.getOldValue())
                        && "Updated description".equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "status".equals(history.getFieldName())
                        && "TODO".equals(history.getOldValue())
                        && "DONE".equals(history.getNewValue())
                        && history.getAction() == TaskHistoryAction.COMPLETED
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "priority".equals(history.getFieldName())
                        && "MEDIUM".equals(history.getOldValue())
                        && "HIGH".equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "dueDate".equals(history.getFieldName())
                        && history.getOldValue() == null
                        && newDueDate.toString().equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                "assignee".equals(history.getFieldName())
                        && userA.getId().toString().equals(history.getOldValue())
                        && userC.getId().toString().equals(history.getNewValue())
                        && history.getAction() == TaskHistoryAction.ASSIGNED
        ));
    }
    @Test
    @DisplayName("Should not return history from another task")
    void test_25() {
        List<TaskHistory> histories =
                taskHistoryRepository.findAllByTaskId(taskA.getId(), Pageable.unpaged())
                        .getContent();

        assertEquals(1, histories.size());
        assertEquals(taskA.getId(), histories.getFirst().getTask().getId());
        assertEquals(TaskHistoryAction.CREATED, histories.getFirst().getAction());
    }
    @Test
    @DisplayName("Should not register history when no task field changes")
    void test_26() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "TODO",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isOk());

        List<TaskHistory> histories =
                taskHistoryRepository.findAllByTaskId(taskA.getId(), Pageable.unpaged())
                        .getContent();

        assertEquals(1, histories.size());
        assertEquals(TaskHistoryAction.CREATED, histories.getFirst().getAction());
    }
    @Test
    @DisplayName("Should register history when assigning and removing an assignee")
    void test_27() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "TODO",
                            "priority": "MEDIUM",
                            "assigneeId": %d
                        }
                        """.formatted(userC.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "TODO",
                            "priority": "MEDIUM",
                            "assigneeId": null
                        }
                        """))
                .andExpect(status().isOk());

        List<TaskHistory> histories =
                taskHistoryRepository.findAllByTaskId(taskA.getId(), Pageable.unpaged())
                        .getContent();

        assertEquals(2, histories.size());

        assertTrue(histories.stream().anyMatch(history ->
                "assignee".equals(history.getFieldName())
                        && history.getAction() == TaskHistoryAction.ASSIGNED
                        && userA.getId().toString().equals(history.getOldValue())
                        && userC.getId().toString().equals(history.getNewValue())
        ));
    }
    @Test
    @DisplayName("Should register history when completing, reopening and canceling a task")
    void test_28() throws Exception {
        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "DONE",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "IN_PROGRESS",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/tasks/{id}", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "title": "Task private A",
                            "description": "test",
                            "status": "CANCELED",
                            "priority": "MEDIUM"
                        }
                        """))
                .andExpect(status().isOk());

        List<TaskHistory> histories =
                taskHistoryRepository.findAllByTaskId(taskA.getId(), Pageable.unpaged())
                        .getContent();

        assertEquals(4, histories.size());

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.COMPLETED
                        && "TODO".equals(history.getOldValue())
                        && "DONE".equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.REOPENED
                        && "DONE".equals(history.getOldValue())
                        && "IN_PROGRESS".equals(history.getNewValue())
        ));

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CANCELED
                        && "IN_PROGRESS".equals(history.getOldValue())
                        && "CANCELED".equals(history.getNewValue())
        ));
    }
    @Test
    @DisplayName("Should not allow non-member to access task history")
    void test_29() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}/history", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        assertEquals(1, taskHistoryRepository
                .findAllByTaskId(taskA.getId(), Pageable.unpaged())
                .getTotalElements());
    }
    @Test
    @DisplayName("Should not allow access to history of a nonexistent task")
    void test_30() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}/history", Long.MAX_VALUE)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }
    @Test
    @DisplayName("Should preserve deletion history when deleting a task")
    void test_31() throws Exception {
        Long taskId = taskA.getId();

        assertEquals(1, taskHistoryRepository.findAllByTaskId(
                taskId, Pageable.unpaged()).getTotalElements());

        mockMvc.perform(delete("/api/tasks/{id}", taskId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        assertEquals(0, taskHistoryRepository.findAllByTaskId(
                taskId, Pageable.unpaged()).getTotalElements());

        var history = taskHistoryRepository.findAllByProjectId(
                projectA.getId(), Pageable.unpaged());

        assertEquals(2, history.getTotalElements());

        TaskHistory deletionHistory = history.getContent().stream()
                .filter(h -> h.getAction() == TaskHistoryAction.DELETED)
                .findFirst()
                .orElseThrow();

        assertNull(deletionHistory.getTask());
    }
    @Test
    @DisplayName("Should allow project members to access project history")
    void test_32() throws Exception {
        mockMvc.perform(get("/api/projects/{projectId}/history", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects/{projectId}/history", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenC))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should not allow non-members to access project history")
    void test_33() throws Exception {
        mockMvc.perform(get("/api/projects/{projectId}/history", projectA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should delete parent task and subtasks while preserving deletion history")
    void test_34() throws Exception {
        Long parentId = taskA.getId();

        var subtask1 = subtaskService.create(
                parentId,
                new SubtaskRequest("Subtask 1", "Description 1"),
                userA.getEmail()
        );

        var subtask2 = subtaskService.create(
                parentId,
                new SubtaskRequest("Subtask 2", "Description 2"),
                userA.getEmail()
        );

        mockMvc.perform(delete("/api/tasks/{id}", parentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        assertTrue(taskRepository.findById(parentId).isEmpty());
        assertTrue(taskRepository.findById(subtask1.id()).isEmpty());
        assertTrue(taskRepository.findById(subtask2.id()).isEmpty());

        var history = taskHistoryRepository.findAllByProjectId(
                projectA.getId(), Pageable.unpaged());

        List<TaskHistory> deletionHistories = history.getContent().stream()
                .filter(h -> h.getAction() == TaskHistoryAction.DELETED)
                .toList();

        assertEquals(3, deletionHistories.size());

        assertTrue(deletionHistories.stream()
                .allMatch(h -> h.getTask() == null));
    }
    @Test
    @DisplayName("Should delete task without subtasks and preserve its history")
    void test_35() throws Exception {
        Long taskId = taskA.getId();

        mockMvc.perform(delete("/api/tasks/{id}", taskId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        assertTrue(taskRepository.findById(taskId).isEmpty());

        var history = taskHistoryRepository.findAllByProjectId(
                projectA.getId(), Pageable.unpaged());

        List<TaskHistory> deletionHistories = history.getContent().stream()
                .filter(h -> h.getAction() == TaskHistoryAction.DELETED)
                .toList();

        assertEquals(1, deletionHistories.size());
        assertNull(deletionHistories.getFirst().getTask());
    }

    @Test
    @DisplayName("Should rollback task completion when next occurrence history creation fails")
    void test_36() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task recurringTask = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = jdbcTemplate.queryForObject(
                "SELECT recurrence_series_id FROM tasks WHERE id = ?",
                Long.class,
                recurringTask.getId()
        );

        assertNotNull(seriesId);

        doThrow(new IllegalStateException("Simulated history creation failure"))
                .when(taskHistoryRepository)
                .save(argThat(history ->
                        history.getAction() == TaskHistoryAction.CREATED
                ));

        assertThrows(
                IllegalStateException.class,
                () -> taskService.complete(recurringTask.getId(), userA.getEmail())
        );

        Task persistedTask = taskRepository.findById(recurringTask.getId())
                .orElseThrow();

        RecurrenceSeries persistedSeries = recurrenceSeriesRepository
                .findById(seriesId)
                .orElseThrow();

        assertEquals(TaskStatus.TODO, persistedTask.getStatus());
        assertFalse(persistedTask.isNextOccurrenceGenerated());

        assertEquals(1, persistedSeries.getOccurrencesCreated());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty()
        );

        assertTrue(
                taskHistoryRepository.findAllByTaskId(
                                recurringTask.getId(),
                                Pageable.unpaged()
                        ).getContent().stream()
                        .noneMatch(history ->
                                history.getAction() == TaskHistoryAction.COMPLETED)
        );
    }

    @Test
    @DisplayName("Should generate next occurrence when recurring task is completed")
    void test_37() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task recurringTask = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = recurringTask.getRecurrenceSeries().getId();

        Task completedTask = taskService.complete(
                recurringTask.getId(),
                userA.getEmail()
        );

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        RecurrenceSeries series = recurrenceSeriesRepository
                .findById(seriesId)
                .orElseThrow();

        assertEquals(TaskStatus.DONE, completedTask.getStatus());

        assertEquals(2, series.getOccurrencesCreated());

        assertEquals(2, nextOccurrence.getRecurrenceSequence());
        assertEquals(startDate.plusDays(1), nextOccurrence.getDueDate());

        assertEquals("Recurring task", nextOccurrence.getTitle());
        assertEquals("Description", nextOccurrence.getDescription());
        assertEquals(TaskPriority.HIGH, nextOccurrence.getPriority());

        assertEquals(userA.getId(), nextOccurrence.getCreatedBy().getId());

        assertTrue(completedTask.isNextOccurrenceGenerated());

        assertNotEquals(completedTask.getId(), nextOccurrence.getId());

        assertTrue(
                taskHistoryRepository.findAllByTaskId(
                                nextOccurrence.getId(),
                                Pageable.unpaged()
                        ).getContent().stream()
                        .anyMatch(history ->
                                history.getAction() == TaskHistoryAction.CREATED
                        )
        );
    }
    @Test
    @DisplayName("Should not generate duplicate occurrence when completion is repeated")
    void test_38() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task recurringTask = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = recurringTask.getRecurrenceSeries().getId();

        taskService.complete(recurringTask.getId(), userA.getEmail());

        taskService.complete(recurringTask.getId(), userA.getEmail());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isPresent()
        );

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 3).isEmpty()
        );

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        assertEquals(2, series.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should end recurrence series after reaching maximum occurrences")
    void test_39() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.AFTER_OCCURRENCES,
                null,
                3,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task secondOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        taskService.complete(secondOccurrence.getId(), userA.getEmail());

        Task thirdOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 3)
                .orElseThrow();

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        assertEquals(3, series.getOccurrencesCreated());
        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());

        assertTrue(thirdOccurrence.getDueDate().isEqual(startDate.plusDays(2)));

        taskService.complete(thirdOccurrence.getId(), userA.getEmail());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 4).isEmpty()
        );

        assertEquals(
                3,
                recurrenceSeriesRepository.findById(seriesId)
                        .orElseThrow()
                        .getOccurrencesCreated()
        );
    }

    @Test
    @DisplayName("Should generate occurrence on the recurrence end date")
    void test_40() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        LocalDate endDate = startDate.plusDays(1);

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.ON_DATE,
                endDate,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task secondOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        assertEquals(endDate, secondOccurrence.getDueDate());
        assertEquals(2, series.getOccurrencesCreated());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, series.getStatus());
    }

    @Test
    @DisplayName("Should end recurrence series when next date exceeds end date")
    void test_41() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        LocalDate endDate = startDate.plusDays(1);

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.ON_DATE,
                endDate,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task secondOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        taskService.complete(secondOccurrence.getId(), userA.getEmail());

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        assertEquals(RecurrenceSeriesStatus.ENDED, series.getStatus());
        assertEquals(2, series.getOccurrencesCreated());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 3).isEmpty()
        );
    }

    @Test
    @DisplayName("Should not generate occurrence for canceled recurrence series")
    void test_42() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        series.cancel();
        recurrenceSeriesRepository.save(series);

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        RecurrenceSeries persistedSeries = recurrenceSeriesRepository
                .findById(seriesId)
                .orElseThrow();

        Task persistedTask = taskRepository.findById(firstOccurrence.getId())
                .orElseThrow();

        assertEquals(RecurrenceSeriesStatus.CANCELED, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());
        assertTrue(persistedTask.isNextOccurrenceGenerated());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty()
        );
    }

    @Test
    @DisplayName("Should preserve task details and assignee in next occurrence")
    void test_43() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Study Java",
                "Complete Spring Boot exercises",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                startDate,
                null,
                userC.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        assertEquals("Study Java", nextOccurrence.getTitle());
        assertEquals("Complete Spring Boot exercises", nextOccurrence.getDescription());
        assertEquals(TaskPriority.HIGH, nextOccurrence.getPriority());
        assertEquals(userC.getId(), nextOccurrence.getAssignee().getId());
    }

    @Test
    @DisplayName("Should copy categories to next occurrence")
    void test_44() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Study Java",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        addCategoryToTask(firstOccurrence.getId(), categoryA);

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        assertEquals(
                Set.of(categoryA.getId()),
                getTaskCategoryIds(nextOccurrence.getId())
        );
    }

    @Test
    @DisplayName("Should preserve planned time in next occurrence")
    void test_45() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        LocalTime startTime = LocalTime.of(9, 30);

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                startTime,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Morning meeting",
                "Daily meeting",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                startTime,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        assertEquals(startDate.plusDays(1), nextOccurrence.getDueDate());
        assertEquals(startTime, nextOccurrence.getDueTime());
    }

    @Test
    @DisplayName("Should register next occurrence history with user who completed previous occurrence")
    void test_46() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        projectMemberRepository.save(
                new ProjectMember(projectA, userB, ProjectRole.MEMBER)
        );

        taskService.complete(firstOccurrence.getId(), userB.getEmail());

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        List<TaskHistory> histories = taskHistoryRepository
                .findAllByTaskId(nextOccurrence.getId(), Pageable.unpaged())
                .getContent();

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CREATED
                        && history.getUser().getId().equals(userB.getId())
        ));
    }

    @Test
    @DisplayName("Should preserve original series creator in next occurrence")
    void test_47() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        projectMemberRepository.save(
                new ProjectMember(projectA, userB, ProjectRole.MEMBER)
        );

        taskService.complete(firstOccurrence.getId(), userB.getEmail());

        Task nextOccurrence = taskRepository
                .findByRecurrenceSeriesIdAndSequence(seriesId, 2)
                .orElseThrow();

        assertEquals(userA.getId(), nextOccurrence.getCreatedBy().getId());
        assertEquals(userA.getId(),
                recurrenceSeriesRepository.findById(seriesId)
                        .orElseThrow()
                        .getCreatedBy()
                        .getId());
    }

    @Test
    @DisplayName("Should not generate next occurrence for non-recurring task")
    void test_48() {
        Task task = taskService.create(
                projectA.getId(),
                "Regular task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.now(),
                null,
                userA.getId(),
                null,
                null,
                userA.getEmail()
        );

        taskService.complete(task.getId(), userA.getEmail());

        Task persistedTask = taskRepository.findById(task.getId())
                .orElseThrow();

        assertNull(persistedTask.getRecurrenceSeries());
        assertFalse(persistedTask.isNextOccurrenceGenerated());
    }

    @Test
    @DisplayName("Should not generate occurrence when completing an already completed task")
    void test_49() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isPresent()
        );

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 3).isEmpty()
        );

        assertEquals(
                2,
                recurrenceSeriesRepository.findById(seriesId)
                        .orElseThrow()
                        .getOccurrencesCreated()
        );
    }

    @Test
    @DisplayName("Should not generate next occurrence for ended recurrence series")
    void test_50() {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        RecurrenceSeries series = recurrenceSeriesRepository.findById(seriesId)
                .orElseThrow();

        series.end();
        recurrenceSeriesRepository.save(series);

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        RecurrenceSeries persistedSeries = recurrenceSeriesRepository
                .findById(seriesId)
                .orElseThrow();

        assertEquals(RecurrenceSeriesStatus.ENDED, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty()
        );
    }
    @Test
    @DisplayName("Should cancel only the current recurrence occurrence")
    void test_51() throws Exception {
        LocalDate startDate = LocalDate.now(
                ZoneId.of("America/Sao_Paulo")
        );

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                null,
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        mockMvc.perform(patch("/api/tasks/{id}/cancel", firstOccurrence.getId())
                        .param("scope", RecurrenceCancellationScope.THIS_OCCURRENCE.name())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        Task persistedTask = taskRepository.findById(firstOccurrence.getId())
                .orElseThrow();

        RecurrenceSeries persistedSeries = recurrenceSeriesRepository
                .findById(seriesId)
                .orElseThrow();

        assertEquals(TaskStatus.CANCELED, persistedTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());

        assertTrue(
                taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty()
        );

        List<TaskHistory> histories = taskHistoryRepository.findAllByTaskId(
                firstOccurrence.getId(),
                Pageable.unpaged()
        ).getContent();

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CANCELED
                        && history.getUser().getId().equals(userA.getId())
        ));
    }
    @Test
    @DisplayName("Should end recurrence series when canceling current and future occurrences")
    void test_52() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(), "Recurring task", "Description",
                TaskStatus.TODO, TaskPriority.MEDIUM,
                startDate, null, userA.getId(), recurrence,null, userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        mockMvc.perform(patch("/api/tasks/{id}/cancel", firstOccurrence.getId())
                        .param("scope", RecurrenceCancellationScope.THIS_AND_FUTURE.name())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        Task persistedTask = taskRepository.findById(firstOccurrence.getId()).orElseThrow();
        RecurrenceSeries persistedSeries = recurrenceSeriesRepository.findById(seriesId).orElseThrow();

        assertEquals(TaskStatus.CANCELED, persistedTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ENDED, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());

        assertTrue(taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty());

        List<TaskHistory> histories = taskHistoryRepository.findAllByTaskId(
                firstOccurrence.getId(), Pageable.unpaged()
        ).getContent();

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CANCELED
                        && history.getUser().getId().equals(userA.getId())
        ));
    }
    @Test
    @DisplayName("Should cancel entire recurrence series")
    void test_53() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(), "Recurring task", "Description",
                TaskStatus.TODO, TaskPriority.MEDIUM,
                startDate, null, userA.getId(), recurrence,null, userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        mockMvc.perform(patch("/api/tasks/{id}/cancel", firstOccurrence.getId())
                        .param("scope", RecurrenceCancellationScope.ENTIRE_SERIES.name())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        Task persistedTask = taskRepository.findById(firstOccurrence.getId()).orElseThrow();
        RecurrenceSeries persistedSeries = recurrenceSeriesRepository.findById(seriesId).orElseThrow();

        assertEquals(TaskStatus.CANCELED, persistedTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.CANCELED, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());

        assertTrue(taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isEmpty());

        List<TaskHistory> histories = taskHistoryRepository.findAllByTaskId(
                firstOccurrence.getId(), Pageable.unpaged()
        ).getContent();

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CANCELED
                        && history.getUser().getId().equals(userA.getId())
        ));
    }
    @Test
    @DisplayName("Should reject recurring task cancellation without scope")
    void test_54() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(), "Recurring task", "Description",
                TaskStatus.TODO, TaskPriority.MEDIUM,
                startDate, null, userA.getId(), recurrence,null, userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        mockMvc.perform(patch("/api/tasks/{id}/cancel", firstOccurrence.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest());

        Task persistedTask = taskRepository.findById(firstOccurrence.getId()).orElseThrow();
        RecurrenceSeries persistedSeries = recurrenceSeriesRepository.findById(seriesId).orElseThrow();

        assertEquals(TaskStatus.TODO, persistedTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, persistedSeries.getStatus());
        assertEquals(1, persistedSeries.getOccurrencesCreated());
    }
    @Test
    @DisplayName("Should cancel non-recurring task without scope")
    void test_55() throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/cancel", taskA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        Task persistedTask = taskRepository.findById(taskA.getId()).orElseThrow();

        assertEquals(TaskStatus.CANCELED, persistedTask.getStatus());
        assertNull(persistedTask.getRecurrenceSeries());

        List<TaskHistory> histories = taskHistoryRepository.findAllByTaskId(
                taskA.getId(), Pageable.unpaged()
        ).getContent();

        assertTrue(histories.stream().anyMatch(history ->
                history.getAction() == TaskHistoryAction.CANCELED
                        && history.getUser().getId().equals(userA.getId())
        ));
    }
    @Test
    @DisplayName("Should reject cancellation of completed recurrence occurrence")
    void test_56() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(), "Recurring task", "Description",
                TaskStatus.TODO, TaskPriority.MEDIUM,
                startDate, null, userA.getId(), recurrence,null, userA.getEmail()
        );

        Long seriesId = firstOccurrence.getRecurrenceSeries().getId();

        taskService.complete(firstOccurrence.getId(), userA.getEmail());

        mockMvc.perform(patch("/api/tasks/{id}/cancel", firstOccurrence.getId())
                        .param("scope", RecurrenceCancellationScope.THIS_OCCURRENCE.name())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest());

        Task persistedTask = taskRepository.findById(firstOccurrence.getId()).orElseThrow();
        RecurrenceSeries persistedSeries = recurrenceSeriesRepository.findById(seriesId).orElseThrow();

        assertEquals(TaskStatus.DONE, persistedTask.getStatus());
        assertEquals(RecurrenceSeriesStatus.ACTIVE, persistedSeries.getStatus());
        assertEquals(2, persistedSeries.getOccurrencesCreated());

        assertTrue(taskRepository.findByRecurrenceSeriesIdAndSequence(seriesId, 2).isPresent());
    }

    @Test
    @DisplayName("Should update a single recurrence occurrence through the API")
    void test_57() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Original description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                LocalTime.of(9, 0),
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        String requestBody = """
            {
                "scope": "THIS_OCCURRENCE",
                "title": "Updated occurrence",
                "description": "Updated description"
            }
            """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        firstOccurrence.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(firstOccurrence.getId()))
                .andExpect(jsonPath("$.title").value("Updated occurrence"))
                .andExpect(jsonPath("$.description").value("Updated description"));

        String persistedTitle = jdbcTemplate.queryForObject(
                "SELECT title FROM tasks WHERE id = ?",
                String.class,
                firstOccurrence.getId()
        );

        String persistedDescription = jdbcTemplate.queryForObject(
                "SELECT description FROM tasks WHERE id = ?",
                String.class,
                firstOccurrence.getId()
        );

        Task persistedTask = taskRepository.findById(firstOccurrence.getId()).orElseThrow();

        assertEquals("Updated occurrence", persistedTitle);
        assertEquals("Updated description", persistedDescription);
        assertEquals(TaskStatus.TODO, persistedTask.getStatus());
    }
    @Test
    @DisplayName("Should update title and description of current and future recurrence occurrences")
    void test_58() throws Exception {
        LocalDate startDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

        RecurrenceRequest recurrence = new RecurrenceRequest(
                RecurrenceFrequency.DAILY,
                1,
                startDate,
                null,
                "America/Sao_Paulo",
                RecurrenceEndType.NEVER,
                null,
                null,
                Set.of()
        );

        Task firstOccurrence = taskService.create(
                projectA.getId(),
                "Recurring task",
                "Original description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                startDate,
                LocalTime.of(9, 0),
                userA.getId(),
                recurrence,
                null,
                userA.getEmail()
        );

        RecurrenceSeries series = firstOccurrence.getRecurrenceSeries();

        Task secondOccurrence = createRecurrenceOccurrence(
                series, userA,
                "Recurring task", "Original description",
                startDate.plusDays(1), LocalTime.of(9, 0), 2
        );

        Task thirdOccurrence = createRecurrenceOccurrence(
                series, userA,
                "Recurring task", "Original description",
                startDate.plusDays(2), LocalTime.of(9, 0), 3
        );

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "title": "Updated recurring task",
            "description": "Updated recurring description"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        firstOccurrence.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        assertEquals(
                "Updated recurring task",
                taskRepository.findById(firstOccurrence.getId()).orElseThrow().getTitle()
        );
        assertEquals(
                "Updated recurring task",
                taskRepository.findById(secondOccurrence.getId()).orElseThrow().getTitle()
        );
        assertEquals(
                "Updated recurring task",
                taskRepository.findById(thirdOccurrence.getId()).orElseThrow().getTitle()
        );

        assertEquals(
                "Updated recurring description",
                taskRepository.findById(firstOccurrence.getId()).orElseThrow().getDescription()
        );
        assertEquals(
                "Updated recurring description",
                taskRepository.findById(secondOccurrence.getId()).orElseThrow().getDescription()
        );
        assertEquals(
                "Updated recurring description",
                taskRepository.findById(thirdOccurrence.getId()).orElseThrow().getDescription()
        );
    }
    @Test
    @DisplayName("Should update priority of current and future recurrence occurrences")
    void test_59() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "priority": "HIGH"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        for (Task occurrence : occurrences) {
            Task updated = taskRepository.findById(occurrence.getId()).orElseThrow();
            assertEquals(TaskPriority.HIGH, updated.getPriority());
        }
    }
    @Test
    @DisplayName("Should update due time of current and future recurrence occurrences")
    void test_60() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "dueTime": "11:30:00"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        for (Task occurrence : occurrences) {
            Task updated = taskRepository.findById(occurrence.getId()).orElseThrow();
            assertEquals(LocalTime.of(11, 30), updated.getDueTime());
        }
    }
    @Test
    @DisplayName("Should update assignee of current and future recurrence occurrences")
    void test_61() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "assigneeId": %d
        }
        """.formatted(userC.getId());

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        for (Task occurrence : occurrences) {
            Task updated = taskRepository.findById(occurrence.getId()).orElseThrow();

            assertNotNull(updated.getAssignee());
            assertEquals(userC.getId(), updated.getAssignee().getId());
        }
    }
    @Test
    @DisplayName("Should update categories of current and future recurrence occurrences")
    void test_62() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "categoryIds": [%d]
        }
        """.formatted(categoryA.getId());

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        for (Task occurrence : occurrences) {
            Set<Long> categoryIds = getTaskCategoryIds(occurrence.getId());

            assertTrue(categoryIds.contains(categoryA.getId()));
        }
    }
    @Test
    @DisplayName("Should update recurrence frequency")
    void test_63() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "frequency": "WEEKLY",
            "weekDays": ["MONDAY"]
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        transactionTemplate.executeWithoutResult(status -> {
            RecurrenceSeries updatedSeries = recurrenceSeriesRepository
                    .findById(occurrences.getFirst().getRecurrenceSeries().getId())
                    .orElseThrow();

            assertEquals(RecurrenceFrequency.WEEKLY, updatedSeries.getFrequency());
            assertEquals(
                    Set.of(RecurrenceWeekDay.MONDAY),
                    updatedSeries.getWeekDays()
            );
        });
    }
    @Test
    @DisplayName("Should recalculate occurrence dates when recurrence start date changes")
    void test_64() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        LocalDate newStartDate = LocalDate.now(
                ZoneId.of("America/Sao_Paulo")
        ).plusDays(5);

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "startDate": "%s"
        }
        """.formatted(newStartDate);

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.get(0).getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        assertEquals(
                newStartDate,
                taskRepository.findById(occurrences.get(0).getId())
                        .orElseThrow().getDueDate()
        );

        assertEquals(
                newStartDate.plusDays(1),
                taskRepository.findById(occurrences.get(1).getId())
                        .orElseThrow().getDueDate()
        );

        assertEquals(
                newStartDate.plusDays(2),
                taskRepository.findById(occurrences.get(2).getId())
                        .orElseThrow().getDueDate()
        );
    }

    @Test
    @DisplayName("Should preserve completed occurrences when updating recurrence series")
    void test_65() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        Task completedOccurrence = taskRepository
                .findById(occurrences.get(1).getId())
                .orElseThrow();

        completedOccurrence.completed();
        taskRepository.save(completedOccurrence);

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "title": "Updated recurring task",
            "priority": "HIGH"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.get(0).getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        Task first = taskRepository.findById(occurrences.get(0).getId())
                .orElseThrow();

        Task completed = taskRepository.findById(occurrences.get(1).getId())
                .orElseThrow();

        Task third = taskRepository.findById(occurrences.get(2).getId())
                .orElseThrow();

        assertEquals("Updated recurring task", first.getTitle());
        assertEquals(TaskPriority.HIGH, first.getPriority());

        assertEquals(TaskStatus.DONE, completed.getStatus());
        assertEquals("Recurring task", completed.getTitle());
        assertEquals(TaskPriority.MEDIUM, completed.getPriority());

        assertEquals("Updated recurring task", third.getTitle());
        assertEquals(TaskPriority.HIGH, third.getPriority());
    }

    @Test
    @DisplayName("Should preserve previous occurrences when updating future recurrence")
    void test_66() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "title": "Updated recurring task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.get(1).getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        Task first = taskRepository.findById(occurrences.get(0).getId()).orElseThrow();
        Task second = taskRepository.findById(occurrences.get(1).getId()).orElseThrow();
        Task third = taskRepository.findById(occurrences.get(2).getId()).orElseThrow();

        assertEquals("Recurring task", first.getTitle());
        assertEquals("Updated recurring task", second.getTitle());
        assertEquals("Updated recurring task", third.getTitle());
    }
    @Test
    @DisplayName("Should update only selected occurrence with THIS_OCCURRENCE scope")
    void test_67() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_OCCURRENCE",
            "title": "Only this occurrence"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.get(1).getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Only this occurrence"));

        Task first = taskRepository.findById(occurrences.get(0).getId()).orElseThrow();
        Task second = taskRepository.findById(occurrences.get(1).getId()).orElseThrow();
        Task third = taskRepository.findById(occurrences.get(2).getId()).orElseThrow();

        assertEquals("Recurring task", first.getTitle());
        assertEquals("Only this occurrence", second.getTitle());
        assertEquals("Recurring task", third.getTitle());
    }
    @Test
    @DisplayName("Should reject recurrence update when series is canceled")
    void test_68() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        RecurrenceSeries series = occurrences.getFirst().getRecurrenceSeries();

        transactionTemplate.executeWithoutResult(status -> {
            RecurrenceSeries managedSeries = recurrenceSeriesRepository
                    .findById(series.getId())
                    .orElseThrow();

            managedSeries.cancel();
        });

        String requestBody = """
        {
            "scope": "THIS_AND_FUTURE",
            "title": "Updated task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject update of completed recurrence occurrence")
    void test_69() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        Task completed = occurrences.getFirst();

        transactionTemplate.executeWithoutResult(status -> {
            Task managedTask = taskRepository.findById(completed.getId()).orElseThrow();
            managedTask.completed();
        });

        String requestBody = """
        {
            "scope": "THIS_OCCURRENCE",
            "title": "Updated task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        completed.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject update of canceled recurrence occurrence")
    void test_70() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        Task canceled = occurrences.getFirst();

        transactionTemplate.executeWithoutResult(status -> {
            Task managedTask = taskRepository.findById(canceled.getId()).orElseThrow();
            managedTask.cancel();
        });

        String requestBody = """
        {
            "scope": "THIS_OCCURRENCE",
            "title": "Updated task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        canceled.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject recurrence update without scope")
    void test_71() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "title": "Updated task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject recurrence update for non-recurring task")
    void test_72() throws Exception {
        String requestBody = """
        {
            "scope": "THIS_OCCURRENCE",
            "title": "Updated task"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject recurrence update from user without project membership")
    void test_73() throws Exception {
        List<Task> occurrences = createThreeDailyOccurrences();

        String requestBody = """
        {
            "scope": "THIS_OCCURRENCE",
            "title": "Unauthorized update"
        }
        """;

        mockMvc.perform(patch(
                        "/api/tasks/{id}/recurrence",
                        occurrences.getFirst().getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound());
    }
    @Test
    @DisplayName("Should reject task creation when dependency ID is null")
    void test_74() throws Exception {
        String request = """
            {
                "title": "Task with null dependency",
                "description": "Test",
                "status": "TODO",
                "priority": "MEDIUM",
                "assigneeId": %d,
                "dependencyTaskIds": [1, null]
            }
            """.formatted(userA.getId());

        mockMvc.perform(post("/api/projects/{projectId}/tasks", projectA.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());
    }
    @Test
    @DisplayName("Should reject task creation when dependency IDs are duplicated")
    void test_75() throws Exception {
        String request = """
            {
                "title": "Task with duplicate dependencies",
                "description": "Test",
                "status": "TODO",
                "priority": "MEDIUM",
                "assigneeId": %d,
                "dependencyTaskIds": [%d, %d]
            }
            """.formatted(
                userA.getId(),
                taskA.getId(),
                taskA.getId()
        );

        mockMvc.perform(post("/api/projects/{projectId}/tasks", projectA.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());
    }
}