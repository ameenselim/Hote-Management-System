package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.Employee;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.Room;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import com.hotel.model.enums.RoleType;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class MaintenanceRequestService {

    private final IMaintenanceRequestDAO requestDAO;
    private final IGenericDAO<Room> roomDAO;
    private final IEmployeeDAO employeeDAO;

    public MaintenanceRequestService(IMaintenanceRequestDAO requestDAO, IGenericDAO<Room> roomDAO, IEmployeeDAO employeeDAO) {
        this.requestDAO = Objects.requireNonNull(requestDAO, "requestDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.employeeDAO = Objects.requireNonNull(employeeDAO, "employeeDAO cannot be null.");
    }

    // ================= Request Lifecycle Operations =================

    public MaintenanceRequest createRequest(int roomId, String description, Priority priority) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }
        validateDescription(description);

        Priority reqPriority = priority != null ? priority : Priority.MEDIUM;
        MaintenanceRequest request = new MaintenanceRequest(room, description.trim(), reqPriority);
        requestDAO.save(request);
        return request;
    }

    public MaintenanceRequest createRequest(int roomId, int employeeId, String description, Priority priority) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }
        validateDescription(description);

        Employee employee = validateAndGetEligibleTechnician(employeeId);
        Priority reqPriority = priority != null ? priority : Priority.MEDIUM;

        MaintenanceRequest request = new MaintenanceRequest(room, employee, description.trim(), reqPriority);
        requestDAO.save(request);
        return request;
    }

    public void assignEmployee(int requestId, int employeeId) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        MaintenanceRequest request = requestDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("MaintenanceRequest not found with ID: " + requestId);
        }

        if (request.getStatus() == MaintenanceStatus.RESOLVED) {
            throw new IllegalStateException("Cannot reassign employee when request is already RESOLVED.");
        }

        Employee employee = validateAndGetEligibleTechnician(employeeId);
        request.assignEmployee(employee);
        requestDAO.update(request);
    }

    public void startProgress(int requestId) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        MaintenanceRequest request = requestDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("MaintenanceRequest not found with ID: " + requestId);
        }

        if (request.getStatus() != MaintenanceStatus.PENDING) {
            throw new IllegalStateException("Progress can only be started from PENDING status. Current status: " + request.getStatus());
        }

        request.markInProgress();
        requestDAO.update(request);
    }

    public void markResolved(int requestId, LocalDate resolvedDate) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        MaintenanceRequest request = requestDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("MaintenanceRequest not found with ID: " + requestId);
        }

        if (request.getStatus() == MaintenanceStatus.RESOLVED) {
            throw new IllegalStateException("Request is already RESOLVED.");
        }

        LocalDate date = resolvedDate != null ? resolvedDate : LocalDate.now();
        request.markResolved(date);
        requestDAO.update(request);
    }

    public void updateRequestStatus(int requestId, MaintenanceStatus newStatus) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("New status cannot be null.");
        }
        MaintenanceRequest request = requestDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("MaintenanceRequest not found with ID: " + requestId);
        }

        MaintenanceStatus current = request.getStatus();
        if (current == newStatus) {
            return;
        }

        if (current == MaintenanceStatus.RESOLVED) {
            throw new IllegalStateException("RESOLVED is a terminal state for request ID " + requestId + "; a recurring issue requires creating a new request.");
        }

        if (current == MaintenanceStatus.PENDING && newStatus == MaintenanceStatus.IN_PROGRESS) {
            request.markInProgress();
        } else if ((current == MaintenanceStatus.IN_PROGRESS || current == MaintenanceStatus.PENDING) && newStatus == MaintenanceStatus.RESOLVED) {
            request.markResolved(LocalDate.now());
        } else {
            throw new IllegalStateException("Invalid status transition from " + current + " to " + newStatus);
        }

        requestDAO.update(request);
    }

    // ================= Option B: Historical Clarifications =================

    public void addClarification(int requestId, String clarification) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        if (clarification == null || clarification.trim().isEmpty()) {
            throw new IllegalArgumentException("Clarification note cannot be null or blank.");
        }
        MaintenanceRequest request = requestDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("MaintenanceRequest not found with ID: " + requestId);
        }

        String entry = "[" + LocalDate.now() + "] " + clarification.trim();
        String currentNotes = request.getClarificationNotes();
        String prospectiveNotes = (currentNotes == null || currentNotes.trim().isEmpty())
                ? entry
                : currentNotes + "\n" + entry;

        if (prospectiveNotes.length() > 1000) {
            throw new IllegalArgumentException("Total clarification notes exceed the maximum limit of 1000 characters.");
        }

        // Preserves the original description completely untouched, appends to separate clarificationNotes
        request.appendClarificationNote(clarification.trim());
        requestDAO.update(request);
    }

    // ================= Read Queries =================

    public Optional<MaintenanceRequest> getRequestById(int requestId) {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Request ID must be positive.");
        }
        return Optional.ofNullable(requestDAO.findById(requestId));
    }

    public List<MaintenanceRequest> getRequestsByRoom(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        return requestDAO.findByRoomId(roomId);
    }

    public List<MaintenanceRequest> getRequestsByEmployee(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        return requestDAO.findByEmployeeId(employeeId);
    }

    public List<MaintenanceRequest> getRequestsByStatus(MaintenanceStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status cannot be null.");
        }
        return requestDAO.findByStatus(status);
    }

    public List<MaintenanceRequest> getRequestsByPriority(Priority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority cannot be null.");
        }
        return requestDAO.findByPriority(priority);
    }

    // ================= Private Validations =================

    private void validateDescription(String description) {
        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Description cannot be null or empty.");
        }
        if (description.trim().length() > 500) {
            throw new IllegalArgumentException("Description cannot exceed 500 characters.");
        }
    }

    private Employee validateAndGetEligibleTechnician(int employeeId) {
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
        if (employee.getUser().getRole() == null || employee.getUser().getRole().getRoleType() != RoleType.MAINTENANCE) {
            throw new IllegalArgumentException("Assigned employee must have the MAINTENANCE role.");
        }
        return employee;
    }
}

