package com.hotel.service;

import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Room;
import com.hotel.model.RoomType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class RoomTypeService {

    private final IGenericDAO<RoomType> roomTypeDAO;
    private final IGenericDAO<Room> roomDAO;

    public RoomTypeService(IGenericDAO<RoomType> roomTypeDAO, IGenericDAO<Room> roomDAO) {
        this.roomTypeDAO = Objects.requireNonNull(roomTypeDAO, "roomTypeDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
    }

    // ================= CRUD & Business Operations =================

    public void createRoomType(RoomType roomType) {
        if (roomType == null) {
            throw new IllegalArgumentException("RoomType cannot be null.");
        }
        validateRoomTypeData(roomType.getName(), roomType.getMaxCapacity(), roomType.getBasePrice());

        String trimmedName = roomType.getName().trim();

        // Check duplicate name
        boolean nameExists = roomTypeDAO.findAll().stream()
                .anyMatch(rt -> rt != null && rt.getName() != null && rt.getName().equalsIgnoreCase(trimmedName));
        if (nameExists) {
            throw new IllegalArgumentException("A RoomType with the name '" + trimmedName + "' already exists.");
        }

        roomType.setName(trimmedName);
        if (roomType.getDescription() != null) {
            roomType.setDescription(roomType.getDescription().trim());
        }
        roomTypeDAO.save(roomType);
    }

    public RoomType getRoomTypeById(int roomTypeId) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }
        return roomTypeDAO.findById(roomTypeId);
    }

    public List<RoomType> getAllRoomTypes() {
        return roomTypeDAO.findAll();
    }

    public RoomType updateBasePrice(int roomTypeId, BigDecimal newPrice) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }
        if (newPrice == null) {
            throw new IllegalArgumentException("Base price cannot be null.");
        }
        if (newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Base price cannot be negative.");
        }

        RoomType existing = roomTypeDAO.findById(roomTypeId);
        if (existing == null) {
            throw new IllegalArgumentException("RoomType not found with ID: " + roomTypeId);
        }

        existing.setBasePrice(newPrice);
        return roomTypeDAO.update(existing);
    }

    public RoomType updateDescription(int roomTypeId, String description) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }

        RoomType existing = roomTypeDAO.findById(roomTypeId);
        if (existing == null) {
            throw new IllegalArgumentException("RoomType not found with ID: " + roomTypeId);
        }

        existing.setDescription(description != null ? description.trim() : null);
        return roomTypeDAO.update(existing);
    }

    public RoomType updateMaxCapacity(int roomTypeId, int newMaxCapacity) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }
        if (newMaxCapacity <= 0) {
            throw new IllegalArgumentException("Maximum capacity must be greater than zero.");
        }

        RoomType existing = roomTypeDAO.findById(roomTypeId);
        if (existing == null) {
            throw new IllegalArgumentException("RoomType not found with ID: " + roomTypeId);
        }

        // Prevent changing maxCapacity to a value lower than the capacity of any existing Room assigned to this RoomType
        List<Room> assignedRooms = getRoomsOfType(roomTypeId);
        for (Room room : assignedRooms) {
            if (room.getCapacity() > newMaxCapacity) {
                throw new IllegalStateException("Cannot reduce maxCapacity to " + newMaxCapacity 
                        + " because Room " + room.getRoomNumber() + " has capacity " + room.getCapacity() + ".");
            }
        }

        existing.setMaxCapacity(newMaxCapacity);
        return roomTypeDAO.update(existing);
    }

    public List<Room> getRoomsOfType(int roomTypeId) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }
        RoomType existing = roomTypeDAO.findById(roomTypeId);
        if (existing == null) {
            throw new IllegalArgumentException("RoomType not found with ID: " + roomTypeId);
        }

        return roomDAO.findAll().stream()
                .filter(r -> r != null && r.getRoomType() != null && r.getRoomType().getRoomTypeId() == roomTypeId)
                .collect(Collectors.toList());
    }

    public void deleteRoomType(int roomTypeId) {
        if (roomTypeId <= 0) {
            throw new IllegalArgumentException("RoomType ID must be positive.");
        }

        RoomType existing = roomTypeDAO.findById(roomTypeId);
        if (existing == null) {
            throw new IllegalArgumentException("RoomType not found with ID: " + roomTypeId);
        }

        List<Room> assignedRooms = getRoomsOfType(roomTypeId);
        if (!assignedRooms.isEmpty()) {
            throw new IllegalStateException("Cannot delete RoomType ID " + roomTypeId + " because " + assignedRooms.size() + " rooms are currently assigned to it.");
        }

        roomTypeDAO.deleteById(roomTypeId);
    }

    private void validateRoomTypeData(String name, int maxCapacity, BigDecimal basePrice) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("RoomType name cannot be null or blank.");
        }
        if (maxCapacity <= 0) {
            throw new IllegalArgumentException("Maximum capacity must be greater than zero.");
        }
        if (basePrice == null) {
            throw new IllegalArgumentException("Base price cannot be null.");
        }
        if (basePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Base price cannot be negative.");
        }
    }
}

