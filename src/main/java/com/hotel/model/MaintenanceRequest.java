package com.hotel.model;

import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Represents a maintenance request for a hotel room.
 * Tracks the issue from reporting through completion.
 * Associated with an existing Room entity.
 *
 * Note: Since no Employee/Staff entity exists in the current project,
 * staff assignment uses a String field (assignedStaffName).
 * This can be migrated to a ManyToOne relationship when a Staff entity is introduced.
 */
@Entity
@Table(name = "MaintenanceRequests")
public class MaintenanceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int requestId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(nullable = false, length = 200)
    private String issueTitle;

    @Column(nullable = false, length = 1000)
    private String issueDescription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceStatus status = MaintenanceStatus.REPORTED;

    @Column(nullable = false)
    private LocalDateTime reportedDate;

    /**
     * Temporary staff assignment using a name/identifier string.
     * Future migration: replace with @ManyToOne to a Staff/Employee entity.
     */
    @Column(length = 100)
    private String assignedStaffName;

    private LocalDateTime resolutionDate;

    @Column(length = 1000)
    private String resolutionNotes;

    // Default Constructor
    public MaintenanceRequest() {
    }

    // Parameterized Constructor
    public MaintenanceRequest(Room room, String issueTitle, String issueDescription,
                              Priority priority, LocalDateTime reportedDate) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (issueTitle == null || issueTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("Issue title cannot be null or empty.");
        }
        if (issueDescription == null || issueDescription.trim().isEmpty()) {
            throw new IllegalArgumentException("Issue description cannot be null or empty.");
        }
        if (reportedDate == null) {
            throw new IllegalArgumentException("Reported date cannot be null.");
        }
        this.room = room;
        this.issueTitle = issueTitle;
        this.issueDescription = issueDescription;
        this.priority = priority != null ? priority : Priority.MEDIUM;
        this.reportedDate = reportedDate;
    }

    // ==================== Getters and Setters ====================

    public int getRequestId() {
        return requestId;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public String getIssueTitle() {
        return issueTitle;
    }

    public void setIssueTitle(String issueTitle) {
        this.issueTitle = issueTitle;
    }

    public String getIssueDescription() {
        return issueDescription;
    }

    public void setIssueDescription(String issueDescription) {
        this.issueDescription = issueDescription;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public MaintenanceStatus getStatus() {
        return status;
    }

    /**
     * Sets the maintenance status with basic transition validation.
     * Completed or cancelled requests cannot be re-opened.
     */
    public void setStatus(MaintenanceStatus newStatus) {
        if (this.status == MaintenanceStatus.COMPLETED
                || this.status == MaintenanceStatus.CANCELLED) {
            if (newStatus != this.status) {
                throw new IllegalStateException(
                        "Cannot change status from " + this.status + " to " + newStatus + ".");
            }
        }
        this.status = newStatus;
    }

    public LocalDateTime getReportedDate() {
        return reportedDate;
    }

    public void setReportedDate(LocalDateTime reportedDate) {
        this.reportedDate = reportedDate;
    }

    public String getAssignedStaffName() {
        return assignedStaffName;
    }

    public void setAssignedStaffName(String assignedStaffName) {
        this.assignedStaffName = assignedStaffName;
    }

    public LocalDateTime getResolutionDate() {
        return resolutionDate;
    }

    public void setResolutionDate(LocalDateTime resolutionDate) {
        this.resolutionDate = resolutionDate;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
    }

    // ==================== Business Methods ====================

    /**
     * Marks the maintenance request as completed with resolution details.
     */
    public void complete(String resolutionNotes, LocalDateTime resolutionDate) {
        if (this.status == MaintenanceStatus.COMPLETED) {
            throw new IllegalStateException("Maintenance request is already completed.");
        }
        if (this.status == MaintenanceStatus.CANCELLED) {
            throw new IllegalStateException("Cannot complete a cancelled maintenance request.");
        }
        if (resolutionDate == null) {
            throw new IllegalArgumentException("Resolution date cannot be null.");
        }
        this.status = MaintenanceStatus.COMPLETED;
        this.resolutionDate = resolutionDate;
        this.resolutionNotes = resolutionNotes;
    }
}
