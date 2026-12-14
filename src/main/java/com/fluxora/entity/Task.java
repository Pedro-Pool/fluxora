package com.fluxora.entity;

import com.fluxora.enums.TaskPriority;
import com.fluxora.enums.TaskStatus;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "tasks")
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column( length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TODO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskPriority priority = TaskPriority.MEDIUM;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_task_id")
    private Task parentTask;

    @OneToMany(mappedBy = "parentTask")
    private Set<Task> subtasks = new HashSet<>();

    private LocalDate dueDate;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updateAt;

    @Column
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false, updatable = false)
    private User createdBy;

    @ManyToMany
    @JoinTable(name = "task_categories", joinColumns = @JoinColumn(name = "task_id"),
    inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurrence_series_id")
    private RecurrenceSeries recurrenceSeries;

    @Column(name = "recurrence_sequence")
    private Integer recurrenceSequence;

    @Column(name = "due_time")
    private LocalTime dueTime;

    @Column(name = "next_occurrence_generated", nullable = false)
    private boolean nextOccurrenceGenerated = false;

    @Column(nullable = false, length = 64)
    private String timezone = "America/Sao_Paulo";

    public Task() {}

    public Task(String title, String description){
        this.title = requireTitle(title);
        this.description = description;
        this.status = TaskStatus.TODO;
        this.priority = TaskPriority.MEDIUM;
        this.timezone = "America/Sao_Paulo";
    }
    public void assignTo(Project project){
        if (project == null){
            throw new IllegalArgumentException("Task project is mandatory");
        }
        this.project = project;
    }

    @PrePersist
    protected void onCreate(){
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null){
            createdAt = now;
        }
        updateAt = now;
    }
    @PreUpdate
    protected void onUpdate(){
        updateAt = LocalDateTime.now();
    }

    public void updateDetails(String title, String description){
        this.title = requireTitle(title);
        this.description = description;
    }

    public void updateRecurrenceDetails(
            String title,
            String description,
            TaskPriority priority,
            LocalDate dueDate,
            LocalTime dueTime,
            User assignee
    ) {
        if (title != null) {
            this.title = requireTitle(title);
        }
        if (priority != null) {
            this.priority = priority;
        }
        if (dueDate != null) {
            this.dueDate = dueDate;
        }

        this.description = description;
        this.dueTime = dueTime;
        this.assignee = assignee;
    }

    public void updatePlanning(
            TaskStatus status,
            TaskPriority priority,
            LocalDate dueDate,
            LocalTime dueTime){

        if (status != null){
            this.status = status;
        }
        if (priority != null){
            this.priority = priority;
        }

        this.dueDate = dueDate;
        this.dueTime = dueTime;
    }
    public void assignTo(User assignee){
        this.assignee = assignee;
    }
    public void setCreatedBy(User createdBy){
        if (createdBy == null){
            throw new IllegalArgumentException("Task creator is mandatory");
        }
        if (this.createdBy != null){
            throw new IllegalStateException("Task creator cannot be changed");
        }

        this.createdBy = createdBy;
    }

    public void associateWithRecurrenceSeries(RecurrenceSeries recurrenceSeries, Integer recurrenceSequence) {
        if (recurrenceSeries == null) {
            throw new IllegalArgumentException("Recurrence series cannot be null");
        }
        if (recurrenceSequence == null || recurrenceSequence <= 0) {
            throw new IllegalArgumentException("Recurrence sequence must be positive");
        }
        if (this.recurrenceSeries != null) {
            throw new IllegalStateException("Task already belongs to a recurrence series");
        }
        if (this.parentTask != null) {
            throw new IllegalStateException("Subtasks cannot belong to a recurrence series");
        }
        Project seriesProject = recurrenceSeries.getProject();

        if (this.project == null || seriesProject == null
                || (this.project != seriesProject
                && (this.project.getId() == null
                || seriesProject.getId() == null
                || !this.project.getId().equals(seriesProject.getId())))) {
            throw new IllegalArgumentException("Task and recurrence series must belong to the same project");
        }
        if (this.dueDate == null) {
            throw new IllegalStateException("A recurring task must have a due date");
        }

        this.recurrenceSeries = recurrenceSeries;
        this.recurrenceSequence = recurrenceSequence;
    }

    public void completed(){
        this.status = TaskStatus.DONE;
        this.completedAt = LocalDateTime.now();
    }
    public void reopen(){
        this.status = TaskStatus.TODO;
        this.completedAt = null;
    }
    public void cancel(){
        this.status = TaskStatus.CANCELED;
        this.completedAt = null;
    }
    public boolean isCompleted(){
        return this.status == TaskStatus.DONE;
    }

    public Set<Category> getCategories(){
        return Set.copyOf(categories);
    }
    public void addCategory(Category category){
        if (category == null){
            throw new IllegalArgumentException("Category is mandatory");
        }
        categories.add(category);
    }

    public void removeCategory(Category category){
        categories.remove(category);
    }

    public void replaceCategories(Set<Category> newCategories) {
        this.categories.clear();

        if (newCategories != null) {
            this.categories.addAll(newCategories);
        }
    }

    public void markNextOccurrenceGenerated() {
        this.nextOccurrenceGenerated = true;
    }

    public void addSubtask(Task subtask){
        if (subtask == null){
            throw new IllegalArgumentException("Subtask cannot be null");
        }
        if (this.parentTask != null){
            throw new IllegalStateException("A subtask cannot have subtask");
        }
        if (subtask == this){
            throw new IllegalArgumentException("A task cannot be its own subtask");
        }
        if (subtask.parentTask != null){
            throw new IllegalStateException("Subtask already has a parent task");
        }
        if (this.id != null && this.id.equals(subtask.id)){
            throw new IllegalArgumentException("A task cannot be its own subtask");
        }

        this.subtasks.add(subtask);
        subtask.parentTask = this;
    }

    public void updateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            throw new IllegalArgumentException("The timezone is mandatory");
        }

        try {
            ZoneId.of(timezone);
        } catch (Exception exception) {
            throw new IllegalArgumentException("The timezone is invalid");
        }

        this.timezone = timezone;
    }

    private String requireTitle(String title){
        if (title == null || title.isBlank()){
            throw new IllegalArgumentException("The task title is mandatory.");
        }
        String normalizedTitle = title.trim();

        if (normalizedTitle.length() > 150){
            throw new IllegalArgumentException("The title must have a maximum of 150 characters.");
        }
        return normalizedTitle;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskStatus getStatus(){
        return status;
    }

    public TaskPriority getPriority(){
        return priority;
    }

    public Task getParentTask() {
        return parentTask;
    }

    public Set<Task> getSubtasks() {
        return subtasks;
    }

    public LocalDate getDueDate(){
        return dueDate;
    }

    public LocalDateTime getCreatedAt(){
        return  createdAt;
    }

    public LocalDateTime getUpdateAt(){
        return updateAt;
    }

    public LocalDateTime getCompletedAt(){
        return completedAt;
    }

    public Project getProject(){
        return project;
    }

    public User getAssignee() {
        return assignee;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public RecurrenceSeries getRecurrenceSeries() {
        return recurrenceSeries;
    }

    public Integer getRecurrenceSequence() {
        return recurrenceSequence;
    }

    public LocalTime getDueTime() {
        return dueTime;
    }

    public boolean isNextOccurrenceGenerated() {
        return nextOccurrenceGenerated;
    }

    public String getTimezone() {
        return timezone;
    }

    @Override
    public boolean equals(Object object){
        if (this == object) {
            return true;
        }
        if (!(object instanceof Task other)){
            return false;
        }
        return id != null && Objects.equals(id, other.id);
    }
    @Override
    public int hashCode(){
        return getClass().hashCode();
    }
}
