package com.hotel.Idao;

import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;

import java.time.LocalDate;
import java.util.List;

public interface IHousekeepingTaskDAO extends IGenericDAO<HousekeepingTask> {
    List<HousekeepingTask> findByRoomId(int roomId);
    List<HousekeepingTask> findByEmployeeId(int employeeId);
    List<HousekeepingTask> findByStatus(CleaningStatus status);
    List<HousekeepingTask> findByAssignedDate(LocalDate date);
    List<HousekeepingTask> findByCompletedDate(LocalDate date);
    boolean existsByRoomId(int roomId);
    boolean existsByEmployeeId(int employeeId);
}

