package com.hotel.Idao;

import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;

import java.util.List;

public interface IMaintenanceRequestDAO extends IGenericDAO<MaintenanceRequest>
{
    List<MaintenanceRequest> findByRoomId(int roomId);
    List<MaintenanceRequest> findByStatus(MaintenanceStatus status);
}
