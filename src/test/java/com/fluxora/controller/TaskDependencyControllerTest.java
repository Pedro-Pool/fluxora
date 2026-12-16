package com.fluxora.controller;

import com.fluxora.entity.*;
import com.fluxora.enums.*;
import com.fluxora.repository.ProjectMemberRepository;
import com.fluxora.repository.TaskDependencyRepository;
import com.fluxora.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskDependencyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private com.fluxora.service.JwtService jwtService;

    @Autowired
    private UserService userService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskDependencyRepository taskDependencyRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    private User owner;
    private Project project;

    private Task taskA;
    private Task taskB;
    private Task taskC;

    private String token;

    @BeforeEach
    void setUp() {
        owner = userService.register(
                "Owner",
                "owner" + UUID.randomUUID() + "@email.com",
                "password123"
        );

        project = projectService.create(
                "Dependency Project",
                "Project for dependency controller tests",
                owner.getEmail()
        );

        token = jwtService.generateToken(owner.getEmail());

        taskA = createTask("Task A", TaskStatus.TODO);
        taskB = createTask("Task B", TaskStatus.TODO);
        taskC = createTask("Task C", TaskStatus.DONE);
    }

    private Task createTask(String title, TaskStatus status) {
        return taskService.create(
                project.getId(),
                title,
                "Integration test task",
                status,
                TaskPriority.MEDIUM,
                null,
                null,
                owner.getId(),
                null,
                null,
                owner.getEmail()
        );
    }

    private String authHeader() {
        return "Bearer " + token;
    }

    private User createProjectMember(String name, ProjectRole role) {
        User member = userService.register(
                name,
                name.toLowerCase() + UUID.randomUUID() + "@email.com",
                "password123"
        );

        projectMemberRepository.save(
                new ProjectMember(project, member, role)
        );

        return member;
    }

    private String authHeader(String email) {
        return "Bearer " + jwtService.generateToken(email);
    }

    @Test
    @DisplayName("Should create a task dependency")
    void test_01() throws Exception {
        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isCreated());

        assertTrue(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskA.getId(),
                taskB.getId()
        ));
    }

    @Test
    @DisplayName("Should reject creating a dependency when task depends on itself")
    void test_02() throws Exception {
        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isConflict());

        assertFalse(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskA.getId(),
                taskA.getId()
        ));
    }

    @Test
    @DisplayName("Should return task dependencies")
    void test_03() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(taskB.getId()))
                .andExpect(jsonPath("$.content[0].title").value(taskB.getTitle()))
                .andExpect(jsonPath("$.content[0].status").value("TODO"));
    }

    @Test
    @DisplayName("Should return an empty page when task has no dependencies")
    void test_04() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Should remove an existing task dependency")
    void test_05() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isNoContent());

        assertFalse(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskA.getId(),
                taskB.getId()
        ));
    }

    @Test
    @DisplayName("Should return not found when removing a nonexistent dependency")
    void test_06() throws Exception {
        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isNotFound());

        assertFalse(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskA.getId(),
                taskB.getId()
        ));
    }

    @Test
    @DisplayName("Should reject removing a dependency without authentication")
    void test_07() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                ))
                .andExpect(status().isUnauthorized());

        assertTrue(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(
                taskA.getId(),
                taskB.getId()
        ));
    }

    @Test
    @DisplayName("Should list one task dependency")
    void test_08() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(taskB.getId()))
                .andExpect(jsonPath("$.content[0].title").value(taskB.getTitle()));
    }

    @Test
    @DisplayName("Should list multiple task dependencies")
    void test_09() throws Exception {
        taskDependencyRepository.saveAll(List.of(
                new TaskDependency(taskA, taskB),
                new TaskDependency(taskA, taskC)
        ));

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("Should return an empty list when task has no dependencies")
    void test_10() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Should return not found when listing dependencies of nonexistent task")
    void test_11() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        999999L
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isNotFound());
    }
    @Test
    @DisplayName("Should list one dependent task")
    void test_12() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents",
                        project.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(taskA.getId()))
                .andExpect(jsonPath("$.content[0].title").value(taskA.getTitle()));
    }

    @Test
    @DisplayName("Should list multiple dependent tasks")
    void test_13() throws Exception {
        taskDependencyRepository.saveAll(List.of(
                new TaskDependency(taskA, taskC),
                new TaskDependency(taskB, taskC)
        ));

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents",
                        project.getId(),
                        taskC.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("Should return an empty list when task has no dependents")
    void test_14() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Should return not found when listing dependents of nonexistent task")
    void test_15() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents",
                        project.getId(),
                        999999L
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should return unblocked status when task has no dependencies")
    void test_16() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(taskA.getId()))
                .andExpect(jsonPath("$.blocked").value(false))
                .andExpect(jsonPath("$.totalDependencies").value(0))
                .andExpect(jsonPath("$.pendingDependencies").value(0));
    }

    @Test
    @DisplayName("Should return unblocked status when all dependencies are DONE")
    void test_17() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskC)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(false))
                .andExpect(jsonPath("$.totalDependencies").value(1))
                .andExpect(jsonPath("$.pendingDependencies").value(0));
    }

    @Test
    @DisplayName("Should return blocked status when task has a pending dependency")
    void test_18() throws Exception {
        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.totalDependencies").value(1))
                .andExpect(jsonPath("$.pendingDependencies").value(1));
    }

    @Test
    @DisplayName("Should return blocked status when some dependencies are pending")
    void test_19() throws Exception {
        taskDependencyRepository.saveAll(List.of(
                new TaskDependency(taskA, taskB),
                new TaskDependency(taskA, taskC)
        ));

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.totalDependencies").value(2))
                .andExpect(jsonPath("$.pendingDependencies").value(1));
    }

    @Test
    @DisplayName("Should return not found when consulting status of nonexistent task")
    void test_20() throws Exception {
        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependency-status",
                        project.getId(),
                        999999L
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should allow project member to add task dependency")
    void test_21() throws Exception {
        User member = createProjectMember("Member", ProjectRole.MEMBER);

        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(member.getEmail())))
                .andExpect(status().isCreated());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isTrue();
    }

    @Test
    @DisplayName("Should allow project member to remove task dependency")
    void test_22() throws Exception {
        User member = createProjectMember("Member", ProjectRole.MEMBER);

        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(member.getEmail())))
                .andExpect(status().isNoContent());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isFalse();
    }

    @Test
    @DisplayName("Should allow project admin to add task dependency")
    void test_23() throws Exception {
        User admin = createProjectMember("Admin", ProjectRole.ADMIN);

        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(admin.getEmail())))
                .andExpect(status().isCreated());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isTrue();
    }

    @Test
    @DisplayName("Should allow project admin to remove task dependency")
    void test_24() throws Exception {
        User admin = createProjectMember("Admin", ProjectRole.ADMIN);

        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(admin.getEmail())))
                .andExpect(status().isNoContent());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isFalse();
    }

    @Test
    @DisplayName("Should allow project owner to add task dependency")
    void test_25() throws Exception {
        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader()))
                .andExpect(status().isCreated());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isTrue();
    }

    @Test
    @DisplayName("Should reject adding dependency by user from another project")
    void test_26() throws Exception {
        User otherUser = userService.register(
                "Other User",
                "other" + UUID.randomUUID() + "@email.com",
                "password123"
        );

        mockMvc.perform(post(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(otherUser.getEmail())))
                .andExpect(status().isNotFound());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isFalse();
    }

    @Test
    @DisplayName("Should reject removing dependency by user from another project")
    void test_27() throws Exception {
        User otherUser = userService.register(
                "Other User",
                "other" + UUID.randomUUID() + "@email.com",
                "password123"
        );

        projectService.create(
                "Other Project",
                "Project without access to original tasks",
                otherUser.getEmail()
        );

        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(delete(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                        project.getId(),
                        taskA.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(otherUser.getEmail())))
                .andExpect(status().isNotFound());

        assertThat(taskDependencyRepository
                .existsByTaskIdAndDependsOnTaskId(taskA.getId(), taskB.getId()))
                .isTrue();
    }

    @Test
    @DisplayName("Should allow project member to query task dependencies")
    void test_28() throws Exception {
        User member = createProjectMember("Member", ProjectRole.MEMBER);

        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies",
                        project.getId(),
                        taskA.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(taskB.getId()));
    }

    @Test
    @DisplayName("Should reject querying dependents by user without project access")
    void test_29() throws Exception {
        User otherUser = userService.register(
                "Other User",
                "other" + UUID.randomUUID() + "@email.com",
                "password123"
        );

        projectService.create(
                "Other Project",
                "Project without access to original tasks",
                otherUser.getEmail()
        );

        taskDependencyRepository.save(
                new TaskDependency(taskA, taskB)
        );

        mockMvc.perform(get(
                        "/api/projects/{projectId}/tasks/{taskId}/dependencies/dependents",
                        project.getId(),
                        taskB.getId()
                )
                        .header(HttpHeaders.AUTHORIZATION, authHeader(otherUser.getEmail())))
                .andExpect(status().isNotFound());
    }
}