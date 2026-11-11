package com.hotel.service;

import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakeHousekeepingTaskDAO implements IHousekeepingTaskDAO {

    private final Map<Integer, HousekeepingTask> database = new HashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    @Override
    public void save(HousekeepingTask entity) {
        if (entity == null) {
            return;
        }
        if (entity.getTaskId() <= 0) {
            entity.setTaskId(idGenerator.getAndIncrement());
        }
        database.put(entity.getTaskId(), entity);
    }

    @Override
    public HousekeepingTask findById(int id) {
        return database.get(id);
    }

    @Override
    public List<HousekeepingTask> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public HousekeepingTask update(HousekeepingTask entity) {
        if (entity == null || entity.getTaskId() <= 0) {
            return null;
        }
        database.put(entity.getTaskId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public List<HousekeepingTask> findByRoomId(int roomId) {
        return database.values().stream()
                .filter(t -> t.getRoom() != null && t.getRoom().getRoomId() == roomId)
                .sorted((a, b) -> Integer.compare(b.getTaskId(), a.getTaskId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<HousekeepingTask> findByEmployeeId(int employeeId) {
        return database.values().stream()
                .filter(t -> t.getAssignedEmployee() != null && t.getAssignedEmployee().getEmployeeId() == employeeId)
                .sorted((a, b) -> Integer.compare(b.getTaskId(), a.getTaskId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<HousekeepingTask> findByStatus(CleaningStatus status) {
        return database.values().stream()
                .filter(t -> t.getCleaningStatus() == status)
                .sorted((a, b) -> Integer.compare(b.getTaskId(), a.getTaskId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<HousekeepingTask> findByAssignedDate(LocalDate date) {
        return database.values().stream()
                .filter(t -> Objects.equals(t.getAssignedDate(), date))
                .sorted((a, b) -> Integer.compare(b.getTaskId(), a.getTaskId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<HousekeepingTask> findByCompletedDate(LocalDate date) {
        return database.values().stream()
                .filter(t -> Objects.equals(t.getCompletedDate(), date))
                .sorted((a, b) -> Integer.compare(b.getTaskId(), a.getTaskId()))
                .collect(Collectors.toList());
    }

    @Override
    public boolean existsByRoomId(int roomId) {
        return database.values().stream()
                .anyMatch(t -> t.getRoom() != null && t.getRoom().getRoomId() == roomId);
    }

    @Override
    public boolean existsByEmployeeId(int employeeId) {
        return database.values().stream()
                .anyMatch(t -> t.getAssignedEmployee() != null && t.getAssignedEmployee().getEmployeeId() == employeeId);
    }

    public void clear() {
        database.clear();
    }
}

