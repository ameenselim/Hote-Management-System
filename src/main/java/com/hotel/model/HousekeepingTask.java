package com.hotel.model;

import com.hotel.model.enums.CleaningStatus;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a housekeeping/cleaning task for a hotel room.
 * Tracks the task from assignment through completion and inspection.
 * Associated with an existing Room entity.
 *
 * Note: Since no Employee/Staff entity exists in the current project,
 * staff assignment uses a String field (assignedStaffName).
 * This can be migrated to a ManyToOne relationship when a Staff entity is introduced.
 */
@Entity
@Table(name = "HousekeepingTasks")
public class HousekeepingTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int taskId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CleaningStatus cleaningStatus = CleaningStatus.PENDING;

    @Column(nullable = false, length = 200)
    private String taskDescription;

    /**
     * Temporary staff assignment using a name/identifier string.
     * Future migration: replace with @ManyToOne to a Staff/Employee entity.
     */
    @Column(length = 100)
    private String assignedStaffName;

    @Column(nullable = false)
    private LocalDate scheduledDate;

    private LocalDateTime completionDate;

    @Column(nullable = false)
    private boolean inspected = false;

    @Column(length = 500)
    private String inspectionNotes;

    @Column(length = 500)
    private String notes;

    // Default Constructor
    public HousekeepingTask() {
    }

    // Parameterized Constructor
    public HousekeepingTask(Room room, String taskDescription, LocalDate scheduledDate) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (taskDescription == null || taskDescription.trim().isEmpty()) {
            throw new IllegalArgumentException("Task description cannot be null or empty.");
        }
        if (scheduledDate == null) {
            throw new IllegalArgumentException("Scheduled date cannot be null.");
        }
        this.room = room;
        this.taskDescription = taskDescription;
        this.scheduledDate = scheduledDate;
    }

    // ==================== Getters and Setters ====================

    public int getTaskId() {
        return taskId;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public CleaningStatus getCleaningStatus() {
        return cleaningStatus;
    }

    /**
     * Sets cleaning status with basic transition validation.
     * Inspected tasks cannot revert to earlier statuses.
     */
    public void setCleaningStatus(CleaningStatus newStatus) {
        if (this.cleaningStatus == CleaningStatus.INSPECTED && newStatus != CleaningStatus.INSPECTED) {
            throw new IllegalStateException(
                    "Cannot change status from INSPECTED to " + newStatus + ".");
        }
        this.cleaningStatus = newStatus;
    }

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public String getAssignedStaffName() {
        return assignedStaffName;
    }

    public void setAssignedStaffName(String assignedStaffName) {
        this.assignedStaffName = assignedStaffName;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public LocalDateTime getCompletionDate() {
        return completionDate;
    }

    public void setCompletionDate(LocalDateTime completionDate) {
        this.completionDate = completionDate;
    }

    public boolean isInspected() {
        return inspected;
    }

    public void setInspected(boolean inspected) {
        this.inspected = inspected;
    }

    public String getInspectionNotes() {
        return inspectionNotes;
    }

    public void setInspectionNotes(String inspectionNotes) {
        this.inspectionNotes = inspectionNotes;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    // ==================== Business Methods ====================

    /**
     * Marks the task as completed with completion timestamp.
     */
    public void completeTask(LocalDateTime completionDate) {
        if (this.cleaningStatus == CleaningStatus.INSPECTED) {
            throw new IllegalStateException("Task is already inspected.");
        }
        if (this.cleaningStatus == CleaningStatus.COMPLETED) {
            throw new IllegalStateException("Task is already completed.");
        }
        if (completionDate == null) {
            throw new IllegalArgumentException("Completion date cannot be null.");
        }
        this.cleaningStatus = CleaningStatus.COMPLETED;
        this.completionDate = completionDate;
    }

    /**
     * Records inspection result for a completed task.
     */
    public void inspect(String inspectionNotes) {
        if (this.cleaningStatus != CleaningStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Only completed tasks can be inspected. Current status: " + this.cleaningStatus);
        }
        this.inspected = true;
        this.inspectionNotes = inspectionNotes;
        this.cleaningStatus = CleaningStatus.INSPECTED;
    }
}
