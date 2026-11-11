package com.hotel.model;

import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "maintenance_requests")
public class MaintenanceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_id")
    private int requestId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = true)
    private Employee assignedEmployee;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "clarification_notes", nullable = true, length = 1000)
    private String clarificationNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MaintenanceStatus status = MaintenanceStatus.PENDING;

    @Column(name = "created_date", nullable = false, updatable = false)
    private LocalDate createdDate = LocalDate.now();

    @Column(name = "resolved_date", nullable = true)
    private LocalDate resolvedDate;

    // Default Constructor (JPA requirement)
    public MaintenanceRequest() {
        this.createdDate = LocalDate.now();
        this.priority = Priority.MEDIUM;
        this.status = MaintenanceStatus.PENDING;
    }

    // Parameterized Constructor: room, description
    public MaintenanceRequest(Room room, String description) {
        this(room, description, Priority.MEDIUM);
    }

    // Parameterized Constructor: room, description, priority
    public MaintenanceRequest(Room room, String description, Priority priority) {
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.description = Objects.requireNonNull(description, "Description cannot be null.");
        this.priority = priority != null ? priority : Priority.MEDIUM;
        this.status = MaintenanceStatus.PENDING;
        this.createdDate = LocalDate.now();
    }

    // Parameterized Constructor: room, assignedEmployee, description, priority
    public MaintenanceRequest(Room room, Employee assignedEmployee, String description, Priority priority) {
        this(room, description, priority);
        this.assignedEmployee = assignedEmployee;
    }

    // Full Constructor
    public MaintenanceRequest(Room room, Employee assignedEmployee, String description, String clarificationNotes,
                              Priority priority, MaintenanceStatus status, LocalDate createdDate, LocalDate resolvedDate) {
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.assignedEmployee = assignedEmployee;
        this.description = Objects.requireNonNull(description, "Description cannot be null.");
        this.clarificationNotes = clarificationNotes;
        this.priority = priority != null ? priority : Priority.MEDIUM;
        this.status = status != null ? status : MaintenanceStatus.PENDING;
        this.createdDate = createdDate != null ? createdDate : LocalDate.now();
        this.resolvedDate = resolvedDate;
    }

    // ================= Domain Helper Methods =================

    public void assignEmployee(Employee employee) {
        this.assignedEmployee = employee;
    }

    public void markInProgress() {
        this.status = MaintenanceStatus.IN_PROGRESS;
    }

    public void markResolved(LocalDate resolvedDate) {
        this.status = MaintenanceStatus.RESOLVED;
        this.resolvedDate = resolvedDate != null ? resolvedDate : LocalDate.now();
    }

    public void appendClarificationNote(String note) {
        if (note == null || note.trim().isEmpty()) {
            throw new IllegalArgumentException("Clarification note cannot be null or blank.");
        }
        String entry = "[" + LocalDate.now() + "] " + note.trim();
        if (this.clarificationNotes == null || this.clarificationNotes.trim().isEmpty()) {
            this.clarificationNotes = entry;
        } else {
            this.clarificationNotes = this.clarificationNotes + "\n" + entry;
        }
    }

    // ================= Getters and Setters =================

    public int getRequestId() {
        return requestId;
    }

    public void setRequestId(int requestId) {
        this.requestId = requestId;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public Employee getAssignedEmployee() {
        return assignedEmployee;
    }

    public void setAssignedEmployee(Employee assignedEmployee) {
        this.assignedEmployee = assignedEmployee;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getClarificationNotes() {
        return clarificationNotes;
    }

    public void setClarificationNotes(String clarificationNotes) {
        this.clarificationNotes = clarificationNotes;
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

    public void setStatus(MaintenanceStatus status) {
        this.status = status;
    }

    public LocalDate getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDate createdDate) {
        this.createdDate = createdDate;
    }

    public LocalDate getResolvedDate() {
        return resolvedDate;
    }

    public void setResolvedDate(LocalDate resolvedDate) {
        this.resolvedDate = resolvedDate;
    }
}

