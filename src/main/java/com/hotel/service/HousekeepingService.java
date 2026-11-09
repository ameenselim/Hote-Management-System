package com.hotel.service;

import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.Room;
import com.hotel.model.enums.CleaningStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service class for managing housekeeping tasks.
 * Handles task creation, assignment, completion, and inspection.
 */
public class HousekeepingService {

    private final IHousekeepingTaskDAO housekeepingDAO;

    public HousekeepingService(IHousekeepingTaskDAO housekeepingDAO) {
        this.housekeepingDAO = housekeepingDAO;
    }

    /**
     * Creates a new housekeeping task for a room.
     */
    public HousekeepingTask createTask(Room room, String taskDescription,
                                       LocalDate scheduledDate) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (taskDescription == null || taskDescription.trim().isEmpty()) {
            throw new IllegalArgumentException("Task description cannot be null or empty.");
        }
        if (scheduledDate == null) {
            throw new IllegalArgumentException("Scheduled date cannot be null.");
        }

        HousekeepingTask task = new HousekeepingTask(room, taskDescription, scheduledDate);
        housekeepingDAO.save(task);
        return task;
    }

    /**
     * Assigns a staff member to a housekeeping task and updates status to ASSIGNED.
     */
    public HousekeepingTask assignWorker(int taskId, String staffName) {
        if (staffName == null || staffName.trim().isEmpty()) {
            throw new IllegalArgumentException("Staff name cannot be null or empty.");
        }

        HousekeepingTask task = housekeepingDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("Housekeeping task not found with ID: " + taskId);
        }

        task.setAssignedStaffName(staffName);
        if (task.getCleaningStatus() == CleaningStatus.PENDING) {
            task.setCleaningStatus(CleaningStatus.ASSIGNED);
        }

        return housekeepingDAO.update(task);
    }

    /**
     * Updates the cleaning status of a task.
     */
    public HousekeepingTask updateCleaningStatus(int taskId, CleaningStatus newStatus) {
        HousekeepingTask task = housekeepingDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("Housekeeping task not found with ID: " + taskId);
        }

        task.setCleaningStatus(newStatus);
        return housekeepingDAO.update(task);
    }

    /**
     * Marks a task as completed with the completion timestamp.
     */
    public HousekeepingTask completeTask(int taskId) {
        HousekeepingTask task = housekeepingDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("Housekeeping task not found with ID: " + taskId);
        }

        task.completeTask(LocalDateTime.now());
        return housekeepingDAO.update(task);
    }

    /**
     * Records an inspection for a completed task.
     */
    public HousekeepingTask recordInspection(int taskId, String inspectionNotes) {
        HousekeepingTask task = housekeepingDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("Housekeeping task not found with ID: " + taskId);
        }

        task.inspect(inspectionNotes);
        return housekeepingDAO.update(task);
    }

    /**
     * Retrieves a task by ID.
     */
    public HousekeepingTask getTaskById(int taskId) {
        return housekeepingDAO.findById(taskId);
    }

    /**
     * Retrieves all tasks for a room.
     */
    public List<HousekeepingTask> getTasksByRoom(int roomId) {
        return housekeepingDAO.findByRoomId(roomId);
    }

    /**
     * Retrieves all tasks with a specific cleaning status.
     */
    public List<HousekeepingTask> getTasksByStatus(CleaningStatus status) {
        return housekeepingDAO.findByStatus(status);
    }

    /**
     * Retrieves all housekeeping tasks.
     */
    public List<HousekeepingTask> getAllTasks() {
        return housekeepingDAO.findAll();
    }
}
