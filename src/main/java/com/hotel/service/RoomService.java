package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.Idao.IStayDAO;
import com.hotel.dao.BookingDAO;
import com.hotel.model.Hotel;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class RoomService {

    private final IGenericDAO<Room> roomDAO;
    private final IGenericDAO<Hotel> hotelDAO;
    private final IGenericDAO<RoomType> roomTypeDAO;
    private final IBookingDAO bookingDAO;
    private final IHousekeepingTaskDAO housekeepingTaskDAO;
    private final IMaintenanceRequestDAO maintenanceRequestDAO;
    private final IStayDAO stayDAO;

    public RoomService(IGenericDAO<Room> roomDAO,
                       IGenericDAO<Hotel> hotelDAO,
                       IGenericDAO<RoomType> roomTypeDAO,
                       IBookingDAO bookingDAO,
                       IHousekeepingTaskDAO housekeepingTaskDAO,
                       IMaintenanceRequestDAO maintenanceRequestDAO,
                       IStayDAO stayDAO) {
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.hotelDAO = Objects.requireNonNull(hotelDAO, "hotelDAO cannot be null.");
        this.roomTypeDAO = Objects.requireNonNull(roomTypeDAO, "roomTypeDAO cannot be null.");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.housekeepingTaskDAO = Objects.requireNonNull(housekeepingTaskDAO, "housekeepingTaskDAO cannot be null.");
        this.maintenanceRequestDAO = Objects.requireNonNull(maintenanceRequestDAO, "maintenanceRequestDAO cannot be null.");
        this.stayDAO = Objects.requireNonNull(stayDAO, "stayDAO cannot be null.");
    }

    // ================= CRUD & Business Operations =================

    public void createRoom(Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        validateRoomBasics(room);

        // Check unique room number
        String roomNumber = room.getRoomNumber().trim();
        boolean numberExists = roomDAO.findAll().stream()
                .anyMatch(r -> r != null && r.getRoomNumber() != null && r.getRoomNumber().equalsIgnoreCase(roomNumber));
        if (numberExists) {
            throw new IllegalArgumentException("A room with the number '" + roomNumber + "' already exists.");
        }
        room.setRoomNumber(roomNumber);

        // Validate and resolve Hotel association if provided
        if (room.getHotel() != null) {
            if (room.getHotel().getHotelId() <= 0) {
                throw new IllegalArgumentException("Hotel must be a persisted entity with a positive ID.");
            }
            Hotel persistedHotel = hotelDAO.findById(room.getHotel().getHotelId());
            if (persistedHotel == null) {
                throw new IllegalArgumentException("Hotel not found with ID: " + room.getHotel().getHotelId());
            }
            room.setHotel(persistedHotel);
        }

        // Validate and resolve RoomType association if provided
        if (room.getRoomType() != null) {
            if (room.getRoomType().getRoomTypeId() <= 0) {
                throw new IllegalArgumentException("RoomType must be a persisted entity with a positive ID.");
            }
            RoomType persistedType = roomTypeDAO.findById(room.getRoomType().getRoomTypeId());
            if (persistedType == null) {
                throw new IllegalArgumentException("RoomType not found with ID: " + room.getRoomType().getRoomTypeId());
            }
            room.setRoomType(persistedType);

            if (room.getCapacity() > persistedType.getMaxCapacity()) {
                throw new IllegalArgumentException("Room capacity (" + room.getCapacity()
                        + ") exceeds assigned RoomType maximum capacity (" + persistedType.getMaxCapacity() + ").");
            }

            // Default Room price to RoomType.basePrice if price is null
            if (room.getPrice() == null) {
                room.setPrice(persistedType.getBasePrice());
            }
        }

        // Validate price
        if (room.getPrice() == null) {
            throw new IllegalArgumentException("Price cannot be null.");
        }
        if (room.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }

        // Maintain bidirectional relationships if present
        if (room.getHotel() != null) {
            try {
                if (room.getHotel().getRooms() == null) {
                    room.getHotel().setRooms(new ArrayList<>());
                }
                if (!room.getHotel().getRooms().contains(room)) {
                    room.getHotel().getRooms().add(room);
                }
            } catch (Exception ignored) {
            }
        }
        if (room.getRoomType() != null) {
            try {
                if (room.getRoomType().getRooms() == null) {
                    room.getRoomType().setRooms(new ArrayList<>());
                }
                if (!room.getRoomType().getRooms().contains(room)) {
                    room.getRoomType().getRooms().add(room);
                }
            } catch (Exception ignored) {
            }
        }

        roomDAO.save(room);
    }

    public Room getRoomById(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        return roomDAO.findById(roomId);
    }

    public List<Room> getAllRooms() {
        return roomDAO.findAll();
    }

    public Room updateRoom(Room room) {
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (room.getRoomId() <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }

        Room existing = roomDAO.findById(room.getRoomId());
        if (existing == null) {
            throw new IllegalArgumentException("Room not found with ID: " + room.getRoomId());
        }

        validateRoomBasics(room);

        String roomNumber = room.getRoomNumber().trim();
        boolean numberExists = roomDAO.findAll().stream()
                .anyMatch(r -> r != null && r.getRoomId() != room.getRoomId()
                        && r.getRoomNumber() != null && r.getRoomNumber().equalsIgnoreCase(roomNumber));
        if (numberExists) {
            throw new IllegalArgumentException("A room with the number '" + roomNumber + "' already exists.");
        }

        // Validate and resolve Hotel association if provided
        Hotel newHotel = null;
        if (room.getHotel() != null) {
            if (room.getHotel().getHotelId() <= 0) {
                throw new IllegalArgumentException("Hotel must be a persisted entity with a positive ID.");
            }
            newHotel = hotelDAO.findById(room.getHotel().getHotelId());
            if (newHotel == null) {
                throw new IllegalArgumentException("Hotel not found with ID: " + room.getHotel().getHotelId());
            }
        }

        // Validate and resolve RoomType association if provided
        RoomType newRoomType = null;
        if (room.getRoomType() != null) {
            if (room.getRoomType().getRoomTypeId() <= 0) {
                throw new IllegalArgumentException("RoomType must be a persisted entity with a positive ID.");
            }
            newRoomType = roomTypeDAO.findById(room.getRoomType().getRoomTypeId());
            if (newRoomType == null) {
                throw new IllegalArgumentException("RoomType not found with ID: " + room.getRoomType().getRoomTypeId());
            }
            if (room.getCapacity() > newRoomType.getMaxCapacity()) {
                throw new IllegalArgumentException("Room capacity (" + room.getCapacity()
                        + ") exceeds assigned RoomType maximum capacity (" + newRoomType.getMaxCapacity() + ").");
            }
        }

        // Price handling: preserve existing price if incoming price is null
        if (room.getPrice() != null) {
            if (room.getPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Price cannot be negative.");
            }
            existing.setPrice(room.getPrice());
        }

        // Synchronize Hotel bidirectional associations
        Hotel oldHotel = existing.getHotel();
        if (oldHotel != null && (newHotel == null || oldHotel.getHotelId() != newHotel.getHotelId())) {
            try {
                if (oldHotel.getRooms() != null) {
                    oldHotel.getRooms().removeIf(r -> r != null && r.getRoomId() == existing.getRoomId());
                }
            } catch (Exception ignored) {
            }
        }
        if (newHotel != null) {
            try {
                if (newHotel.getRooms() == null) {
                    newHotel.setRooms(new ArrayList<>());
                }
                boolean alreadyInNew = newHotel.getRooms().stream()
                        .anyMatch(r -> r != null && r.getRoomId() == existing.getRoomId());
                if (!alreadyInNew) {
                    newHotel.getRooms().add(existing);
                }
            } catch (Exception ignored) {
            }
        }

        // Synchronize RoomType bidirectional associations
        RoomType oldRoomType = existing.getRoomType();
        if (oldRoomType != null && (newRoomType == null || oldRoomType.getRoomTypeId() != newRoomType.getRoomTypeId())) {
            try {
                if (oldRoomType.getRooms() != null) {
                    oldRoomType.getRooms().removeIf(r -> r != null && r.getRoomId() == existing.getRoomId());
                }
            } catch (Exception ignored) {
            }
        }
        if (newRoomType != null) {
            try {
                if (newRoomType.getRooms() == null) {
                    newRoomType.setRooms(new ArrayList<>());
                }
                boolean alreadyInNew = newRoomType.getRooms().stream()
                        .anyMatch(r -> r != null && r.getRoomId() == existing.getRoomId());
                if (!alreadyInNew) {
                    newRoomType.getRooms().add(existing);
                }
            } catch (Exception ignored) {
            }
        }

        existing.setRoomNumber(roomNumber);
        existing.setCapacity(room.getCapacity());
        existing.setRoomStatus(room.getRoomStatus());
        existing.setHotel(newHotel);
        existing.setRoomType(newRoomType);

        return roomDAO.update(existing);
    }

    public void updateRoomStatus(int roomId, RoomStatus newStatus) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("RoomStatus cannot be null.");
        }

        Room existing = roomDAO.findById(roomId);
        if (existing == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        existing.setRoomStatus(newStatus);
        roomDAO.update(existing);
    }

    public void updateRoomPrice(int roomId, BigDecimal newPrice) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }
        if (newPrice == null) {
            throw new IllegalArgumentException("Price cannot be null.");
        }
        if (newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }

        Room existing = roomDAO.findById(roomId);
        if (existing == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        existing.setPrice(newPrice);
        roomDAO.update(existing);
    }

    public void deleteRoom(int roomId) {
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }

        Room existing = roomDAO.findById(roomId);
        if (existing == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        // Protect booking history and referential integrity
        if (bookingDAO.hasBookingHistory(roomId)) {
            throw new IllegalStateException("Cannot delete Room ID " + roomId + " because it is referenced in booking history.");
        }

        // Protect historical housekeeping records
        if (housekeepingTaskDAO.existsByRoomId(roomId)) {
            throw new IllegalStateException("Cannot delete Room ID " + roomId + " because it is referenced in historical housekeeping tasks.");
        }

        // Protect historical maintenance records
        if (maintenanceRequestDAO.existsByRoomId(roomId)) {
            throw new IllegalStateException("Cannot delete Room ID " + roomId + " because it is referenced in historical maintenance requests.");
        }

        // Protect historical stay records
        if (stayDAO.existsByRoomId(roomId)) {
            throw new IllegalStateException("Cannot delete Room ID " + roomId + " because it is referenced in historical stay records.");
        }

        // Clean up bidirectional associations in memory
        if (existing.getHotel() != null) {
            try {
                if (existing.getHotel().getRooms() != null) {
                    existing.getHotel().getRooms().removeIf(r -> r != null && r.getRoomId() == roomId);
                }
            } catch (Exception ignored) {
            }
        }
        if (existing.getRoomType() != null) {
            try {
                if (existing.getRoomType().getRooms() != null) {
                    existing.getRoomType().getRooms().removeIf(r -> r != null && r.getRoomId() == roomId);
                }
            } catch (Exception ignored) {
            }
        }

        roomDAO.deleteById(roomId);
    }

    private void validateRoomBasics(Room room) {
        if (room.getRoomNumber() == null || room.getRoomNumber().trim().isEmpty()) {
            throw new IllegalArgumentException("Room number cannot be null or blank.");
        }
        if (room.getCapacity() <= 0) {
            throw new IllegalArgumentException("Room capacity must be greater than zero.");
        }
        if (room.getRoomStatus() == null) {
            throw new IllegalArgumentException("Room status cannot be null.");
        }
    }
}
