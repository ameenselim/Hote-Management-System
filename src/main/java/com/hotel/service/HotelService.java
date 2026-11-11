package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.model.Hotel;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

public class HotelService {

    private final IGenericDAO<Hotel> hotelDAO;
    private final IGenericDAO<Room> roomDAO;
    private final IBookingDAO bookingDAO;
    private final IGenericDAO<RoomType> roomTypeDAO;

    public HotelService(IGenericDAO<Hotel> hotelDAO, IGenericDAO<Room> roomDAO, IBookingDAO bookingDAO, IGenericDAO<RoomType> roomTypeDAO) {
        this.hotelDAO = Objects.requireNonNull(hotelDAO, "hotelDAO cannot be null.");
        this.roomDAO = Objects.requireNonNull(roomDAO, "roomDAO cannot be null.");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.roomTypeDAO = Objects.requireNonNull(roomTypeDAO, "roomTypeDAO cannot be null.");
    }

    public HotelService(IGenericDAO<Hotel> hotelDAO, IGenericDAO<Room> roomDAO, IBookingDAO bookingDAO) {
        this(hotelDAO, roomDAO, bookingDAO, new GenericDAO<>(RoomType.class));
    }

    // ================= CRUD Operations =================

    public void createHotel(Hotel hotel) {
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel cannot be null.");
        }
        validateHotelDetails(hotel.getName(), hotel.getAddress());

        // Check duplicate name
        boolean nameExists = hotelDAO.findAll().stream()
                .anyMatch(h -> h != null && h.getName() != null && h.getName().equalsIgnoreCase(hotel.getName().trim()));
        if (nameExists) {
            throw new IllegalArgumentException("A hotel with the name '" + hotel.getName().trim() + "' already exists.");
        }

        hotel.setName(hotel.getName().trim());
        hotel.setAddress(hotel.getAddress().trim());
        hotelDAO.save(hotel);
    }

    public Hotel getHotelById(int hotelId) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        return hotelDAO.findById(hotelId);
    }

    public List<Hotel> getAllHotels() {
        return hotelDAO.findAll();
    }

    public Hotel updateHotelDetails(int hotelId, String name, String address) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        validateHotelDetails(name, address);

        Hotel existing = hotelDAO.findById(hotelId);
        if (existing == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }

        String trimmedName = name.trim();
        String trimmedAddress = address.trim();

        // Check duplicate name excluding current hotel
        boolean nameExists = hotelDAO.findAll().stream()
                .anyMatch(h -> h != null && h.getHotelId() != hotelId
                        && h.getName() != null && h.getName().equalsIgnoreCase(trimmedName));
        if (nameExists) {
            throw new IllegalArgumentException("A hotel with the name '" + trimmedName + "' already exists.");
        }

        existing.setName(trimmedName);
        existing.setAddress(trimmedAddress);
        return hotelDAO.update(existing);
    }

    public void deleteHotel(int hotelId) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        Hotel existing = hotelDAO.findById(hotelId);
        if (existing == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }

        // Prevent deleting hotel if it has rooms attached
        List<Room> rooms = getRooms(hotelId);
        if (!rooms.isEmpty()) {
            throw new IllegalStateException("Cannot delete hotel with ID " + hotelId + " because it still contains " + rooms.size() + " rooms.");
        }

        hotelDAO.deleteById(hotelId);
    }

    // ================= Room Management Methods =================

    public void addRoom(int hotelId, Room room) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        Hotel hotel = hotelDAO.findById(hotelId);
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }
        addRoom(hotel, room);
    }

    public void addRoom(Hotel hotel, Room room) {
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel cannot be null.");
        }
        if (room == null) {
            throw new IllegalArgumentException("Room cannot be null.");
        }
        if (hotel.getHotelId() <= 0) {
            throw new IllegalArgumentException("Hotel must be a persisted entity with a positive ID.");
        }
        if (room.getRoomId() <= 0) {
            throw new IllegalArgumentException("Room must be a persisted entity with a positive ID.");
        }

        Hotel persistedHotel = hotelDAO.findById(hotel.getHotelId());
        if (persistedHotel == null) {
            throw new IllegalArgumentException("Hotel not found in database with ID: " + hotel.getHotelId());
        }

        Room persistedRoom = roomDAO.findById(room.getRoomId());
        if (persistedRoom == null) {
            throw new IllegalArgumentException("Room not found in database with ID: " + room.getRoomId());
        }

        // Prevent assigning a room that already belongs to another Hotel
        if (persistedRoom.getHotel() != null && persistedRoom.getHotel().getHotelId() != persistedHotel.getHotelId()) {
            throw new IllegalStateException("Room " + persistedRoom.getRoomNumber() + " already belongs to Hotel ID " + persistedRoom.getHotel().getHotelId());
        }

        boolean alreadyAdded = false;
        try {
            if (persistedHotel.getRooms() != null) {
                alreadyAdded = persistedHotel.getRooms().stream()
                        .anyMatch(r -> r != null && (r.getRoomId() == persistedRoom.getRoomId()
                                || (r.getRoomNumber() != null && r.getRoomNumber().equalsIgnoreCase(persistedRoom.getRoomNumber()))));
            }
        } catch (Exception e) {
            alreadyAdded = getRooms(persistedHotel.getHotelId()).stream()
                    .anyMatch(r -> r != null && (r.getRoomId() == persistedRoom.getRoomId()
                            || (r.getRoomNumber() != null && r.getRoomNumber().equalsIgnoreCase(persistedRoom.getRoomNumber()))));
        }
        if (alreadyAdded) {
            throw new IllegalStateException("Room " + persistedRoom.getRoomNumber() + " is already assigned to this Hotel.");
        }

        // Maintain bidirectional relationship
        persistedRoom.setHotel(persistedHotel);
        try {
            if (persistedHotel.getRooms() != null && !persistedHotel.getRooms().contains(persistedRoom)) {
                persistedHotel.getRooms().add(persistedRoom);
            }
        } catch (Exception ignored) {
            // In real JPA with detached entities, collection is lazily loaded; roomDAO.update persists the owning FK
        }

        // Keep caller objects synchronized in memory if different instances
        if (room != persistedRoom) {
            room.setHotel(persistedHotel);
        }
        if (hotel != persistedHotel && hotel.getRooms() != null) {
            try {
                if (!hotel.getRooms().contains(persistedRoom)) {
                    hotel.getRooms().add(persistedRoom);
                }
            } catch (Exception ignored) {
            }
        }

        // Persist room assignment
        roomDAO.update(persistedRoom);
        try {
            hotelDAO.update(persistedHotel);
        } catch (Exception ignored) {
        }
    }

    public void removeRoom(int hotelId, int roomId) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        if (roomId <= 0) {
            throw new IllegalArgumentException("Room ID must be positive.");
        }

        Hotel hotel = hotelDAO.findById(hotelId);
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }

        Room room = roomDAO.findById(roomId);
        if (room == null) {
            throw new IllegalArgumentException("Room not found with ID: " + roomId);
        }

        if (room.getHotel() == null || room.getHotel().getHotelId() != hotelId) {
            throw new IllegalStateException("Room ID " + roomId + " is not associated with Hotel ID " + hotelId);
        }

        // Check active or future bookings: cannot detach room if it has active or future reservations
        if (bookingDAO.hasActiveOrFutureBookings(roomId, LocalDate.now())) {
            throw new IllegalStateException("Cannot remove Room ID " + roomId + " from hotel because it has active or future bookings.");
        }

        // Detach relationship without deleting Room entity
        room.setHotel(null);
        roomDAO.update(room);

        if (hotel.getRooms() != null) {
            try {
                hotel.getRooms().removeIf(r -> r != null && r.getRoomId() == roomId);
                hotelDAO.update(hotel);
            } catch (Exception ignored) {
            }
        }
    }

    public List<Room> getRooms(int hotelId) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        Hotel hotel = hotelDAO.findById(hotelId);
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }

        // Query rooms through roomDAO to avoid LazyInitializationException
        return roomDAO.findAll().stream()
                .filter(r -> r != null && r.getHotel() != null && r.getHotel().getHotelId() == hotelId)
                .collect(Collectors.toList());
    }

    public List<Room> findAvailableRooms(int hotelId, RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
        if (hotelId <= 0) {
            throw new IllegalArgumentException("Hotel ID must be positive.");
        }
        if (checkIn == null || checkOut == null) {
            throw new IllegalArgumentException("Check-in and check-out dates are required.");
        }
        if (!checkIn.isBefore(checkOut)) {
            throw new IllegalArgumentException("Check-in date must be before check-out date.");
        }
        if (checkIn.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past.");
        }

        Hotel hotel = hotelDAO.findById(hotelId);
        if (hotel == null) {
            throw new IllegalArgumentException("Hotel not found with ID: " + hotelId);
        }

        // Validate RoomType if provided
        if (roomType != null) {
            if (roomType.getRoomTypeId() <= 0) {
                throw new IllegalArgumentException("RoomType must be a persisted entity with a positive ID.");
            }
            RoomType persistedType = roomTypeDAO.findById(roomType.getRoomTypeId());
            if (persistedType == null) {
                throw new IllegalArgumentException("RoomType not found with ID: " + roomType.getRoomTypeId());
            }
        }

        List<Room> hotelRooms = getRooms(hotelId);

        return hotelRooms.stream()
                .filter(Objects::nonNull)
                // Filter by RoomType if supplied (strictly by persisted roomTypeId)
                .filter(r -> {
                    if (roomType == null) {
                        return true;
                    }
                    return r.getRoomType() != null && r.getRoomType().getRoomTypeId() == roomType.getRoomTypeId();
                })
                // Respect authoritative RoomStatus: reject OCCUPIED and MAINTENANCE
                .filter(r -> r.getRoomStatus() == RoomStatus.AVAILABLE)
                // Check booking overlaps via bookingDAO
                .filter(r -> !bookingDAO.existsOverlap(r.getRoomId(), checkIn, checkOut, 0))
                .collect(Collectors.toList());
    }

    private void validateHotelDetails(String name, String address) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Hotel name cannot be null or blank.");
        }
        if (address == null || address.trim().isEmpty()) {
            throw new IllegalArgumentException("Hotel address cannot be null or blank.");
        }
    }
}
