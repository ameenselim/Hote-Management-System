package com.hotel.Idao;

import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;

import java.time.LocalDate;
import java.util.List;

public interface IMaintenanceRequestDAO extends IGenericDAO<MaintenanceRequest> {
    List<MaintenanceRequest> findByRoomId(int roomId);
    List<MaintenanceRequest> findByEmployeeId(int employeeId);
    List<MaintenanceRequest> findByStatus(MaintenanceStatus status);
    List<MaintenanceRequest> findByPriority(Priority priority);
    List<MaintenanceRequest> findByCreatedDate(LocalDate date);
    List<MaintenanceRequest> findByResolvedDate(LocalDate date);
    boolean existsByRoomId(int roomId);
    boolean existsByEmployeeId(int employeeId);
}

