package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.Employee;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.Room;
import com.hotel.model.enums.CleaningStatus;
import com.hotel.model.enums.RoleType;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class HousekeepingTaskService {

    private final IHousekeepingTaskDAO taskDAO;
    private final IGenericDAO<Room> roomDAO;
    private final IEmployeeDAO employeeDAO;

    public HousekeepingTaskService(IHousekeepingTaskDAO taskDAO, IGenericDAO<Room> roomDAO, IEmployeeDAO employeeDAO) {
        this.taskDAO = Objects.requireNonNull(taskDAO, "taskDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.employeeDAO = Objects.requireNonNull(employeeDAO, "employeeDAO cannot be null.");
    }

    // ================= Task Lifecycle Operations =================

    public HousekeepingTask createTask(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        HousekeepingTask task = new HousekeepingTask(room);
        taskDAO.save(task);
        return task;
    }

    public HousekeepingTask createTask(int roomId, int employeeId, LocalDate assignedDate) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        Employee employee = validateAndGetEligibleHousekeeper(employeeId);
        LocalDate date = assignedDate != null ? assignedDate : LocalDate.now();

        HousekeepingTask task = new HousekeepingTask(room, employee, date);
        taskDAO.save(task);
        return task;
    }

    public void assignEmployee(int taskId, int employeeId, LocalDate assignedDate) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        HousekeepingTask task = taskDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + taskId);
        }

        CleaningStatus currentStatus = task.getCleaningStatus();
        if (currentStatus == CleaningStatus.CLEAN || currentStatus == CleaningStatus.INSPECTED) {
            throw new IllegalStateException("Cannot reassign employee when task is in " + currentStatus + " status.");
        }

        Employee employee = validateAndGetEligibleHousekeeper(employeeId);
        LocalDate date = assignedDate != null ? assignedDate : LocalDate.now();

        task.assignEmployee(employee, date);
        taskDAO.update(task);
    }

    public void startCleaning(int taskId) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        HousekeepingTask task = taskDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + taskId);
        }

        if (task.getCleaningStatus() != CleaningStatus.DIRTY) {
            throw new IllegalStateException("Cleaning can only be started from DIRTY status. Current status: " + task.getCleaningStatus());
        }

        task.markCleaning();
        taskDAO.update(task);
    }

    public void markClean(int taskId, LocalDate completedDate) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        HousekeepingTask task = taskDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + taskId);
        }

        if (task.getCleaningStatus() != CleaningStatus.CLEANING) {
            throw new IllegalStateException("Task can only be marked clean from CLEANING status. Current status: " + task.getCleaningStatus());
        }

        LocalDate date = completedDate != null ? completedDate : LocalDate.now();
        task.markClean(date);
        taskDAO.update(task);
    }

    public void markInspected(int taskId) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        HousekeepingTask task = taskDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + taskId);
        }

        if (task.getCleaningStatus() != CleaningStatus.CLEAN) {
            throw new IllegalStateException("Task can only be marked inspected from CLEAN status. Current status: " + task.getCleaningStatus());
        }

        task.markInspected();
        taskDAO.update(task);
    }

    public HousekeepingTask restartCleaningCycle(int inspectedTaskId) {
        if (inspectedTaskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        HousekeepingTask previousTask = taskDAO.findById(inspectedTaskId);
        if (previousTask == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + inspectedTaskId);
        }

        if (previousTask.getCleaningStatus() != CleaningStatus.INSPECTED) {
            throw new IllegalStateException("A restart cleaning cycle can only be initiated from an INSPECTED task. Current status: " + previousTask.getCleaningStatus());
        }

        // Preserve previousTask permanently. Create a NEW task for the same room.
        HousekeepingTask newTask = new HousekeepingTask(previousTask.getRoom());
        taskDAO.save(newTask);
        return newTask;
    }

    public void updateTaskStatus(int taskId, CleaningStatus newStatus) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("New status cannot be null.");
        }
        HousekeepingTask task = taskDAO.findById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("HousekeepingTask not found with ID: " + taskId);
        }

        CleaningStatus current = task.getCleaningStatus();
        if (current == newStatus) {
            return;
        }

        if (current == CleaningStatus.INSPECTED) {
            throw new IllegalStateException("INSPECTED is a terminal state for task ID " + taskId + "; create a new task to clean room again.");
        }

        if (current == CleaningStatus.DIRTY && newStatus == CleaningStatus.CLEANING) {
            task.markCleaning();
        } else if (current == CleaningStatus.CLEANING && newStatus == CleaningStatus.CLEAN) {
            task.markClean(LocalDate.now());
        } else if (current == CleaningStatus.CLEAN && newStatus == CleaningStatus.INSPECTED) {
            task.markInspected();
        } else {
            throw new IllegalStateException("Invalid status transition from " + current + " to " + newStatus);
        }

        taskDAO.update(task);
    }

    // ================= Read Queries =================

    public Optional<HousekeepingTask> getTaskById(int taskId) {
        if (taskId <= 0) {
            throw new IllegalArgumentException("Task ID must be positive.");
        }
        return Optional.ofNullable(taskDAO.findById(taskId));
    }

    public List<HousekeepingTask> getTasksByRoom(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        return taskDAO.findByRoomId(roomId);
    }

    public List<HousekeepingTask> getTasksByEmployee(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        return taskDAO.findByEmployeeId(employeeId);
    }

    public List<HousekeepingTask> getTasksByStatus(CleaningStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status cannot be null.");
        }
        return taskDAO.findByStatus(status);
    }

    // ================= Private Validations =================

    private Employee validateAndGetEligibleHousekeeper(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        Employee employee = employeeDAO.findById(employeeId);
        if (employee == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }
        if (employee.getUser() == null || !employee.getUser().isActive()) {
            throw new IllegalStateException("Assigned employee must have an active user account.");
        }
        if (employee.getUser().getRole() == null || employee.getUser().getRole().getRoleType() != RoleType.HOUSEKEEPING) {
            throw new IllegalArgumentException("Assigned employee must have the HOUSEKEEPING role.");
        }
        return employee;
    }
}

