package com.hotel.model;

import com.hotel.model.enums.CleaningStatus;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "housekeeping_tasks")
public class HousekeepingTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id")
    private int taskId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = true)
    private Employee assignedEmployee;

    @Enumerated(EnumType.STRING)
    @Column(name = "cleaning_status", nullable = false, length = 20)
    private CleaningStatus cleaningStatus = CleaningStatus.DIRTY;

    @Column(name = "assigned_date", nullable = true)
    private LocalDate assignedDate;

    @Column(name = "completed_date", nullable = true)
    private LocalDate completedDate;

    // Default Constructor (JPA requirement)
    public HousekeepingTask() {
        this.cleaningStatus = CleaningStatus.DIRTY;
    }

    // Parameterized Constructor: room only
    public HousekeepingTask(Room room) {
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.cleaningStatus = CleaningStatus.DIRTY;
    }

    // Parameterized Constructor: room, assignedEmployee, assignedDate
    public HousekeepingTask(Room room, Employee assignedEmployee, LocalDate assignedDate) {
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.assignedEmployee = assignedEmployee;
        this.assignedDate = assignedDate;
        this.cleaningStatus = CleaningStatus.DIRTY;
    }

    // Full Constructor
    public HousekeepingTask(Room room, Employee assignedEmployee, CleaningStatus cleaningStatus, LocalDate assignedDate, LocalDate completedDate) {
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.assignedEmployee = assignedEmployee;
        this.cleaningStatus = cleaningStatus != null ? cleaningStatus : CleaningStatus.DIRTY;
        this.assignedDate = assignedDate;
        this.completedDate = completedDate;
    }

    // ================= Domain Helper Methods =================

    public void assignEmployee(Employee employee, LocalDate assignedDate) {
        this.assignedEmployee = employee;
        this.assignedDate = assignedDate != null ? assignedDate : LocalDate.now();
    }

    public void markCleaning() {
        this.cleaningStatus = CleaningStatus.CLEANING;
    }

    public void markClean(LocalDate completedDate) {
        this.cleaningStatus = CleaningStatus.CLEAN;
        this.completedDate = completedDate != null ? completedDate : LocalDate.now();
    }

    public void markInspected() {
        this.cleaningStatus = CleaningStatus.INSPECTED;
    }

    // ================= Getters and Setters =================

    public int getTaskId() {
        return taskId;
    }

    public void setTaskId(int taskId) {
        this.taskId = taskId;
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

    public CleaningStatus getCleaningStatus() {
        return cleaningStatus;
    }

    public void setCleaningStatus(CleaningStatus cleaningStatus) {
        this.cleaningStatus = cleaningStatus;
    }

    public LocalDate getAssignedDate() {
        return assignedDate;
    }

    public void setAssignedDate(LocalDate assignedDate) {
        this.assignedDate = assignedDate;
    }

    public LocalDate getCompletedDate() {
        return completedDate;
    }

    public void setCompletedDate(LocalDate completedDate) {
        this.completedDate = completedDate;
    }
}

