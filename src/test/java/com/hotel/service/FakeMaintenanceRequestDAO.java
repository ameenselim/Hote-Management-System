package com.hotel.service;

import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class FakeMaintenanceRequestDAO implements IMaintenanceRequestDAO {

    private final Map<Integer, MaintenanceRequest> database = new HashMap<>();
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    @Override
    public void save(MaintenanceRequest entity) {
        if (entity == null) {
            return;
        }
        if (entity.getRequestId() <= 0) {
            entity.setRequestId(idGenerator.getAndIncrement());
        }
        database.put(entity.getRequestId(), entity);
    }

    @Override
    public MaintenanceRequest findById(int id) {
        return database.get(id);
    }

    @Override
    public List<MaintenanceRequest> findAll() {
        return new ArrayList<>(database.values());
    }

    @Override
    public MaintenanceRequest update(MaintenanceRequest entity) {
        if (entity == null || entity.getRequestId() <= 0) {
            return null;
        }
        database.put(entity.getRequestId(), entity);
        return entity;
    }

    @Override
    public void deleteById(int id) {
        database.remove(id);
    }

    @Override
    public List<MaintenanceRequest> findByRoomId(int roomId) {
        return database.values().stream()
                .filter(m -> m.getRoom() != null && m.getRoom().getRoomId() == roomId)
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceRequest> findByEmployeeId(int employeeId) {
        return database.values().stream()
                .filter(m -> m.getAssignedEmployee() != null && m.getAssignedEmployee().getEmployeeId() == employeeId)
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceRequest> findByStatus(MaintenanceStatus status) {
        return database.values().stream()
                .filter(m -> m.getStatus() == status)
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceRequest> findByPriority(Priority priority) {
        return database.values().stream()
                .filter(m -> m.getPriority() == priority)
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceRequest> findByCreatedDate(LocalDate date) {
        return database.values().stream()
                .filter(m -> Objects.equals(m.getCreatedDate(), date))
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<MaintenanceRequest> findByResolvedDate(LocalDate date) {
        return database.values().stream()
                .filter(m -> Objects.equals(m.getResolvedDate(), date))
                .sorted((a, b) -> Integer.compare(b.getRequestId(), a.getRequestId()))
                .collect(Collectors.toList());
    }

    @Override
    public boolean existsByRoomId(int roomId) {
        return database.values().stream()
                .anyMatch(m -> m.getRoom() != null && m.getRoom().getRoomId() == roomId);
    }

    @Override
    public boolean existsByEmployeeId(int employeeId) {
        return database.values().stream()
                .anyMatch(m -> m.getAssignedEmployee() != null && m.getAssignedEmployee().getEmployeeId() == employeeId);
    }

    public void clear() {
        database.clear();
    }
}

