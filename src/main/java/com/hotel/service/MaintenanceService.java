package com.hotel.service;

import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.Room;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service class for managing maintenance requests for hotel rooms.
 * Handles the full lifecycle from request creation to completion.
 */
public class MaintenanceService {

    private final IMaintenanceRequestDAO maintenanceDAO;

    public MaintenanceService(IMaintenanceRequestDAO maintenanceDAO) {
        this.maintenanceDAO = maintenanceDAO;
    }

    /**
     * Creates a new maintenance request for a room.
     */
    public MaintenanceRequest createRequest(Room room, String issueTitle,
                                            String issueDescription, Priority priority) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (issueTitle == null || issueTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("Issue title cannot be null or empty.");
        }
        if (issueDescription == null || issueDescription.trim().isEmpty()) {
            throw new IllegalArgumentException("Issue description cannot be null or empty.");
        }

        MaintenanceRequest request = new MaintenanceRequest(
                room, issueTitle, issueDescription,
                priority != null ? priority : Priority.MEDIUM,
                LocalDateTime.now()
        );

        maintenanceDAO.save(request);
        return request;
    }

    /**
     * Assigns a staff member to a maintenance request and changes status to APPROVED.
     */
    public MaintenanceRequest assignTask(int requestId, String staffName) {
        if (staffName == null || staffName.trim().isEmpty()) {
            throw new IllegalArgumentException("Staff name cannot be null or empty.");
        }

        MaintenanceRequest request = maintenanceDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("Maintenance request not found with ID: " + requestId);
        }

        request.setAssignedStaffName(staffName);
        if (request.getStatus() == MaintenanceStatus.REPORTED) {
            request.setStatus(MaintenanceStatus.APPROVED);
        }

        return maintenanceDAO.update(request);
    }

    /**
     * Updates the status of a maintenance request.
     */
    public MaintenanceRequest updateStatus(int requestId, MaintenanceStatus newStatus) {
        MaintenanceRequest request = maintenanceDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("Maintenance request not found with ID: " + requestId);
        }

        request.setStatus(newStatus);
        return maintenanceDAO.update(request);
    }

    /**
     * Marks a maintenance request as completed with resolution details.
     */
    public MaintenanceRequest completeMaintenance(int requestId, String resolutionNotes) {
        MaintenanceRequest request = maintenanceDAO.findById(requestId);
        if (request == null) {
            throw new IllegalArgumentException("Maintenance request not found with ID: " + requestId);
        }

        request.complete(resolutionNotes, LocalDateTime.now());
        return maintenanceDAO.update(request);
    }

    /**
     * Retrieves a maintenance request by ID.
     */
    public MaintenanceRequest getRequestById(int requestId) {
        return maintenanceDAO.findById(requestId);
    }

    /**
     * Retrieves all maintenance requests for a room.
     */
    public List<MaintenanceRequest> getRequestsByRoom(int roomId) {
        return maintenanceDAO.findByRoomId(roomId);
    }

    /**
     * Retrieves all maintenance requests with a specific status.
     */
    public List<MaintenanceRequest> getRequestsByStatus(MaintenanceStatus status) {
        return maintenanceDAO.findByStatus(status);
    }

    /**
     * Retrieves all maintenance requests.
     */
    public List<MaintenanceRequest> getAllRequests() {
        return maintenanceDAO.findAll();
    }
}
