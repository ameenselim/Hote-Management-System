package com.hotel.Idao;

import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;

import java.util.List;

public interface IHousekeepingTaskDAO extends IGenericDAO<HousekeepingTask>
{
    List<HousekeepingTask> findByRoomId(int roomId);
    List<HousekeepingTask> findByStatus(CleaningStatus status);
}
