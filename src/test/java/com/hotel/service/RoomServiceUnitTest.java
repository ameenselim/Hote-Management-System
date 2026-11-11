package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Booking;
import com.hotel.model.Hotel;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoomServiceUnitTest {

    private FakeGenericDAO<Room> fakeRoomDAO;
    private FakeGenericDAO<Hotel> fakeHotelDAO;
    private FakeGenericDAO<RoomType> fakeRoomTypeDAO;
    private FakeBookingDAO fakeBookingDAO;
    private FakeHousekeepingTaskDAO fakeHousekeepingTaskDAO;
    private FakeMaintenanceRequestDAO fakeMaintenanceRequestDAO;
    private FakeStayDAO fakeStayDAO;
    private RoomService roomService;

    private Hotel testHotel;
    private RoomType testRoomType;

    @BeforeEach
    void setUp() {
        fakeRoomDAO = new FakeGenericDAO<>();
        fakeHotelDAO = new FakeGenericDAO<>();
        fakeRoomTypeDAO = new FakeGenericDAO<>();
        fakeBookingDAO = new FakeBookingDAO();
        fakeHousekeepingTaskDAO = new FakeHousekeepingTaskDAO();
        fakeMaintenanceRequestDAO = new FakeMaintenanceRequestDAO();
        fakeStayDAO = new FakeStayDAO();
        roomService = new RoomService(fakeRoomDAO, fakeHotelDAO, fakeRoomTypeDAO, fakeBookingDAO,
                fakeHousekeepingTaskDAO, fakeMaintenanceRequestDAO, fakeStayDAO);

        testHotel = new Hotel("Nile View Hotel", "Corniche El Nil, Cairo");
        testHotel.setHotelId(1);
        fakeHotelDAO.save(testHotel);

        testRoomType = new RoomType("Deluxe Double", "King size bed with river view", 2, BigDecimal.valueOf(180.00));
        testRoomType.setRoomTypeId(1);
        fakeRoomTypeDAO.save(testRoomType);
    }

    @Test
    @DisplayName("Create valid Room succeeds and maintains relationships")
    void testCreateValidRoom() {
        Room room = new Room("R101", 2, BigDecimal.valueOf(180.00), RoomStatus.AVAILABLE, testHotel, testRoomType);
        roomService.createRoom(room);

        assertEquals(1, fakeRoomDAO.findAll().size());
        assertEquals("R101", room.getRoomNumber());
        assertSame(testHotel, room.getHotel());
        assertSame(testRoomType, room.getRoomType());
    }

    @Test
    @DisplayName("Create Room defaults price to RoomType basePrice if price is null")
    void testCreateRoom_DefaultsPriceToRoomTypeBasePrice() {
        Room room = new Room("R102", 2, null, RoomStatus.AVAILABLE, testHotel, testRoomType);
        roomService.createRoom(room);

        assertNotNull(room.getPrice());
        assertEquals(testRoomType.getBasePrice(), room.getPrice());
    }

    @Test
    @DisplayName("Create Room rejects null room, blank roomNumber, or duplicate roomNumber")
    void testCreateRoom_RejectsInvalidNumber() {
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(null));
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(new Room("", 2, BigDecimal.TEN, RoomStatus.AVAILABLE)));
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(new Room("   ", 2, BigDecimal.TEN, RoomStatus.AVAILABLE)));

        Room r1 = new Room("R101", 2, BigDecimal.TEN, RoomStatus.AVAILABLE);
        roomService.createRoom(r1);

        Room rDuplicate = new Room("r101", 2, BigDecimal.valueOf(20.00), RoomStatus.AVAILABLE);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(rDuplicate));
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Create Room rejects non-positive capacity or capacity exceeding RoomType maxCapacity")
    void testCreateRoom_RejectsInvalidCapacity() {
        // Capacity <= 0
        assertThrows(IllegalArgumentException.class, () ->
                roomService.createRoom(new Room("R103", 0, BigDecimal.TEN, RoomStatus.AVAILABLE)));
        assertThrows(IllegalArgumentException.class, () ->
                roomService.createRoom(new Room("R103", -1, BigDecimal.TEN, RoomStatus.AVAILABLE)));

        // Capacity > testRoomType.maxCapacity (2)
        Room roomExceeding = new Room("R104", 3, BigDecimal.TEN, RoomStatus.AVAILABLE, testHotel, testRoomType);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                roomService.createRoom(roomExceeding));
        assertTrue(ex.getMessage().contains("exceeds assigned RoomType maximum capacity"));
    }

    @Test
    @DisplayName("Create Room rejects null roomStatus or negative price")
    void testCreateRoom_RejectsNullStatusOrNegativePrice() {
        assertThrows(IllegalArgumentException.class, () ->
                roomService.createRoom(new Room("R105", 2, BigDecimal.TEN, null)));
        assertThrows(IllegalArgumentException.class, () ->
                roomService.createRoom(new Room("R105", 2, BigDecimal.valueOf(-10.00), RoomStatus.AVAILABLE)));
    }

    @Test
    @DisplayName("Create Room rejects transient or nonexistent Hotel or RoomType")
    void testCreateRoom_RejectsTransientOrNonexistentHotelOrType() {
        Hotel transientHotel = new Hotel("Transient", "Nowhere");
        transientHotel.setHotelId(0);
        Room roomTransientHotel = new Room("R106", 2, BigDecimal.TEN, RoomStatus.AVAILABLE, transientHotel, testRoomType);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(roomTransientHotel));

        Hotel ghostHotel = new Hotel("Ghost", "Nowhere");
        ghostHotel.setHotelId(999); // Not in fakeHotelDAO
        Room roomGhostHotel = new Room("R107", 2, BigDecimal.TEN, RoomStatus.AVAILABLE, ghostHotel, testRoomType);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(roomGhostHotel));

        RoomType transientType = new RoomType("Transient", "Desc", 4, BigDecimal.TEN);
        transientType.setRoomTypeId(0);
        Room roomTransientType = new Room("R108", 2, BigDecimal.TEN, RoomStatus.AVAILABLE, testHotel, transientType);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(roomTransientType));

        RoomType ghostType = new RoomType("Ghost", "Desc", 4, BigDecimal.TEN);
        ghostType.setRoomTypeId(888); // Not in fakeRoomTypeDAO
        Room roomGhostType = new Room("R109", 2, BigDecimal.TEN, RoomStatus.AVAILABLE, testHotel, ghostType);
        assertThrows(IllegalArgumentException.class, () -> roomService.createRoom(roomGhostType));
    }

    @Test
    @DisplayName("Update room synchronizes old and new Hotel and RoomType collections")
    void testUpdateRoom_SynchronizesOldAndNewHotelAndRoomType() {
        // Setup existing room in testHotel and testRoomType
        Room room = new Room("R200", 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE, testHotel, testRoomType);
        room.setRoomId(200);
        fakeRoomDAO.save(room);
        testHotel.getRooms().add(room);
        testRoomType.getRooms().add(room);

        // Setup hotel 2 and roomType 2
        Hotel hotel2 = new Hotel("Pyramid View Hotel", "Giza");
        hotel2.setHotelId(2);
        fakeHotelDAO.save(hotel2);

        RoomType roomType2 = new RoomType("Royal Suite", "Penthouse", 4, BigDecimal.valueOf(500.00));
        roomType2.setRoomTypeId(2);
        fakeRoomTypeDAO.save(roomType2);

        // Create update payload reassigning to hotel2 and roomType2
        Room updatePayload = new Room("R200", 2, BigDecimal.valueOf(175.00), RoomStatus.AVAILABLE, hotel2, roomType2);
        updatePayload.setRoomId(200);

        roomService.updateRoom(updatePayload);

        // Verify removed from old associations
        assertFalse(testHotel.getRooms().contains(room), "Room must be removed from old hotel's collection");
        assertFalse(testRoomType.getRooms().contains(room), "Room must be removed from old roomType's collection");

        // Verify added to new associations
        assertTrue(hotel2.getRooms().contains(room), "Room must be added to new hotel's collection");
        assertTrue(roomType2.getRooms().contains(room), "Room must be added to new roomType's collection");
        assertEquals(hotel2, room.getHotel());
        assertEquals(roomType2, room.getRoomType());

        // Now update associations to null
        Room detachPayload = new Room("R200", 2, BigDecimal.valueOf(175.00), RoomStatus.AVAILABLE, null, null);
        detachPayload.setRoomId(200);

        roomService.updateRoom(detachPayload);

        assertFalse(hotel2.getRooms().contains(room), "Room must be removed from hotel2's collection when set to null");
        assertFalse(roomType2.getRooms().contains(room), "Room must be removed from roomType2's collection when set to null");
        assertNull(room.getHotel());
        assertNull(room.getRoomType());
    }

    @Test
    @DisplayName("Update room preserves existing price when incoming price is null")
    void testUpdateRoom_PreservesExistingPriceWhenNull() {
        Room room = new Room("R201", 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE);
        room.setRoomId(201);
        fakeRoomDAO.save(room);

        // Incoming update payload with null price
        Room updatePayload = new Room("R201", 2, null, RoomStatus.AVAILABLE);
        updatePayload.setRoomId(201);

        Room updated = roomService.updateRoom(updatePayload);
        assertEquals(BigDecimal.valueOf(150.00), updated.getPrice(), "Existing price must be preserved when incoming price is null");
    }

    @Test
    @DisplayName("Update room rejects transient or non-existent Hotel or RoomType")
    void testUpdateRoom_RejectsTransientOrNonExistentAssociations() {
        Room room = new Room("R202", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(202);
        fakeRoomDAO.save(room);

        Hotel transientHotel = new Hotel("Transient", "Nowhere");
        transientHotel.setHotelId(0);
        Room updateTransientHotel = new Room("R202", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE, transientHotel, null);
        updateTransientHotel.setRoomId(202);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(updateTransientHotel));

        Hotel ghostHotel = new Hotel("Ghost", "Nowhere");
        ghostHotel.setHotelId(999);
        Room updateGhostHotel = new Room("R202", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE, ghostHotel, null);
        updateGhostHotel.setRoomId(202);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(updateGhostHotel));

        RoomType transientType = new RoomType("Transient", "Desc", 4, BigDecimal.TEN);
        transientType.setRoomTypeId(0);
        Room updateTransientType = new Room("R202", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE, null, transientType);
        updateTransientType.setRoomId(202);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(updateTransientType));

        RoomType ghostType = new RoomType("Ghost", "Desc", 4, BigDecimal.TEN);
        ghostType.setRoomTypeId(999);
        Room updateGhostType = new Room("R202", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE, null, ghostType);
        updateGhostType.setRoomId(202);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(updateGhostType));
    }

    @Test
    @DisplayName("getRoomById returns room or null, and rejects non-positive ID")
    void testGetRoomById() {
        Room room = new Room("R210", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(210);
        fakeRoomDAO.save(room);

        assertNotNull(roomService.getRoomById(210));
        assertNull(roomService.getRoomById(999));
        assertThrows(IllegalArgumentException.class, () -> roomService.getRoomById(0));
        assertThrows(IllegalArgumentException.class, () -> roomService.getRoomById(-1));
    }

    @Test
    @DisplayName("getAllRooms returns all rooms")
    void testGetAllRooms() {
        assertEquals(0, roomService.getAllRooms().size());

        Room room = new Room("R211", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(211);
        fakeRoomDAO.save(room);

        assertEquals(1, roomService.getAllRooms().size());
    }

    @Test
    @DisplayName("Update room rejects null, non-positive ID, and non-existent room")
    void testUpdateRoom_Validation() {
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(null));

        Room invalidId = new Room("R212", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        invalidId.setRoomId(0);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(invalidId));

        Room ghost = new Room("R212", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        ghost.setRoomId(999);
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoom(ghost));
    }

    @Test
    @DisplayName("Update room status updates status and validates input")
    void testUpdateRoomStatus() {
        Room room = new Room("R203", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(203);
        fakeRoomDAO.save(room);

        roomService.updateRoomStatus(203, RoomStatus.MAINTENANCE);
        assertEquals(RoomStatus.MAINTENANCE, room.getRoomStatus());

        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomStatus(0, RoomStatus.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomStatus(-1, RoomStatus.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomStatus(203, null));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomStatus(999, RoomStatus.AVAILABLE));
    }

    @Test
    @DisplayName("Update room price updates price and validates non-negative and positive ID")
    void testUpdateRoomPrice() {
        Room room = new Room("R204", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(204);
        fakeRoomDAO.save(room);

        roomService.updateRoomPrice(204, BigDecimal.valueOf(129.99));
        assertEquals(BigDecimal.valueOf(129.99), room.getPrice());

        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomPrice(0, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomPrice(-1, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomPrice(999, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomPrice(204, null));
        assertThrows(IllegalArgumentException.class, () -> roomService.updateRoomPrice(204, BigDecimal.valueOf(-5.00)));
    }

    @Test
    @DisplayName("Delete room rejects non-positive and non-existent IDs")
    void testDeleteRoom_InvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> roomService.deleteRoom(0));
        assertThrows(IllegalArgumentException.class, () -> roomService.deleteRoom(-1));
        assertThrows(IllegalArgumentException.class, () -> roomService.deleteRoom(999));
    }

    @Test
    @DisplayName("Delete room rejects deletion when room has booking history")
    void testDeleteRoom_RejectsWhenBookingHistoryExists() {
        Room room = new Room("R205", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(205);
        fakeRoomDAO.save(room);

        fakeBookingDAO.hasHistoryResult = true; // Room has booking records

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomService.deleteRoom(205));
        assertTrue(ex.getMessage().contains("referenced in booking history"));
        assertNotNull(fakeRoomDAO.findById(205), "Room must not be deleted from DAO");
    }

    @Test
    @DisplayName("Delete room removes room from DAO and cleans up bidirectional associations when no booking history")
    void testDeleteRoom_SucceedsWhenNoBookingHistory() {
        Room room = new Room("R206", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE, testHotel, testRoomType);
        room.setRoomId(206);
        fakeRoomDAO.save(room);
        testHotel.getRooms().add(room);
        testRoomType.getRooms().add(room);

        fakeBookingDAO.hasHistoryResult = false; // No booking history

        roomService.deleteRoom(206);

        assertNull(fakeRoomDAO.findById(206));
        assertFalse(testHotel.getRooms().contains(room));
        assertFalse(testRoomType.getRooms().contains(room));
    }

    @Test
    @DisplayName("Delete room rejects deletion when room has housekeeping tasks")
    void testDeleteRoom_RejectsWhenHousekeepingTasksExist() {
        Room room = new Room("R207", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(207);
        fakeRoomDAO.save(room);

        com.hotel.model.HousekeepingTask task = new com.hotel.model.HousekeepingTask(room);
        fakeHousekeepingTaskDAO.save(task);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomService.deleteRoom(207));
        assertTrue(ex.getMessage().contains("historical housekeeping tasks"));
        assertNotNull(fakeRoomDAO.findById(207), "Room must not be deleted");
    }

    @Test
    @DisplayName("Delete room rejects deletion when room has maintenance requests")
    void testDeleteRoom_RejectsWhenMaintenanceRequestsExist() {
        Room room = new Room("R208", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(208);
        fakeRoomDAO.save(room);

        com.hotel.model.MaintenanceRequest request = new com.hotel.model.MaintenanceRequest(room, "Fix window latch");
        fakeMaintenanceRequestDAO.save(request);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomService.deleteRoom(208));
        assertTrue(ex.getMessage().contains("historical maintenance requests"));
        assertNotNull(fakeRoomDAO.findById(208), "Room must not be deleted");
    }

    @Test
    @DisplayName("Delete room rejects deletion when room has historical stays")
    void testDeleteRoom_RejectsWhenStaysExist() {
        Room room = new Room("R209", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        room.setRoomId(209);
        fakeRoomDAO.save(room);

        Booking booking = new Booking();
        booking.setBookingId(301);
        com.hotel.model.Guest guest = new com.hotel.model.Guest("John", "Doe", "010", "john@doe.com", "NID209");
        guest.setGuestId(9);
        fakeStayDAO.save(new com.hotel.model.Stay(booking, room, guest, java.time.LocalDateTime.now()));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomService.deleteRoom(209));
        assertTrue(ex.getMessage().contains("historical stay records"));
        assertNotNull(fakeRoomDAO.findById(209), "Room must not be deleted");
    }

    // ================= Test Doubles =================

    private static class FakeGenericDAO<T> implements IGenericDAO<T> {
        private final List<T> store = new ArrayList<>();

        @Override
        public void save(T entity) {
            store.add(entity);
        }

        @Override
        public T findById(int id) {
            for (T item : store) {
                if (item instanceof Room && ((Room) item).getRoomId() == id) {
                    return item;
                }
                if (item instanceof Hotel && ((Hotel) item).getHotelId() == id) {
                    return item;
                }
                if (item instanceof RoomType && ((RoomType) item).getRoomTypeId() == id) {
                    return item;
                }
            }
            return null;
        }

        @Override
        public List<T> findAll() {
            return new ArrayList<>(store);
        }

        @Override
        public T update(T entity) {
            return entity;
        }

        @Override
        public void deleteById(int id) {
            T found = findById(id);
            if (found != null) {
                store.remove(found);
            }
        }
    }

    private static class FakeBookingDAO implements IBookingDAO {
        boolean hasHistoryResult = false;
        boolean hasActiveResult = false;

        @Override
        public void save(Booking entity) {}
        @Override
        public Booking findById(int id) { return null; }
        @Override
        public List<Booking> findAll() { return new ArrayList<>(); }
        @Override
        public Booking update(Booking entity) { return entity; }
        @Override
        public void deleteById(int id) {}
        @Override
        public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
            return false;
        }
        @Override
        public boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate) {
            return hasActiveResult;
        }
        @Override
        public boolean hasBookingHistory(int roomId) {
            return hasHistoryResult;
        }
        @Override
        public boolean hasPackageBookingHistory(int packageId) {
            return false;
        }
        @Override
        public boolean hasServiceBookingHistory(int serviceId) {
            return false;
        }
        @Override
        public boolean existsByBookingReference(String bookingReference, int excludeBookingId) {
            return false;
        }
    }
}
