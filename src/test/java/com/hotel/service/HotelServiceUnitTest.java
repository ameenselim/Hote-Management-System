package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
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

class HotelServiceUnitTest {

    private FakeGenericDAO<Hotel> fakeHotelDAO;
    private FakeGenericDAO<Room> fakeRoomDAO;
    private FakeGenericDAO<RoomType> fakeRoomTypeDAO;
    private FakeBookingDAO fakeBookingDAO;
    private HotelService hotelService;

    private Hotel testHotel;
    private Room testRoom1;
    private Room testRoom2;

    @BeforeEach
    void setUp() {
        fakeHotelDAO = new FakeGenericDAO<>();
        fakeRoomDAO = new FakeGenericDAO<>();
        fakeRoomTypeDAO = new FakeGenericDAO<>();
        fakeBookingDAO = new FakeBookingDAO();
        hotelService = new HotelService(fakeHotelDAO, fakeRoomDAO, fakeBookingDAO, fakeRoomTypeDAO);

        testHotel = new Hotel("Grand Royal", "123 Nile Corniche, Cairo");
        testHotel.setHotelId(1);
        fakeHotelDAO.save(testHotel);

        testRoom1 = new Room("R101", 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE);
        testRoom1.setRoomId(101);
        fakeRoomDAO.save(testRoom1);

        testRoom2 = new Room("R102", 3, BigDecimal.valueOf(250.00), RoomStatus.AVAILABLE);
        testRoom2.setRoomId(102);
        fakeRoomDAO.save(testRoom2);
    }

    @Test
    @DisplayName("Create valid hotel succeeds and saves to DAO")
    void testCreateValidHotel() {
        Hotel newHotel = new Hotel("Sunrise Resort", "Hurghada Red Sea");
        hotelService.createHotel(newHotel);

        assertEquals(2, fakeHotelDAO.findAll().size());
        assertEquals("Sunrise Resort", newHotel.getName());
        assertEquals("Hurghada Red Sea", newHotel.getAddress());
    }

    @Test
    @DisplayName("Create hotel rejects null hotel, blank name, or blank address")
    void testCreateHotel_RejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(null));
        assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(new Hotel("", "Address")));
        assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(new Hotel("   ", "Address")));
        assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(new Hotel("Name", "")));
        assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(new Hotel("Name", "   ")));
    }

    @Test
    @DisplayName("Create hotel rejects duplicate hotel name")
    void testCreateHotel_RejectsDuplicateName() {
        Hotel duplicate = new Hotel("grand royal", "Different Address");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> hotelService.createHotel(duplicate));
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Add valid room to hotel assigns room and maintains bidirectional relationship")
    void testAddRoom_Success() {
        hotelService.addRoom(1, testRoom1);

        assertEquals(1, testHotel.getRooms().size());
        assertSame(testHotel, testRoom1.getHotel());
        assertEquals(testHotel.getHotelId(), testRoom1.getHotel().getHotelId());
    }

    @Test
    @DisplayName("Add room rejects transient hotel (ID <= 0 or not found in DB)")
    void testAddRoom_RejectsTransientHotel() {
        Hotel transientHotel = new Hotel("Transient Hotel", "Address");
        transientHotel.setHotelId(0);
        assertThrows(IllegalArgumentException.class, () -> hotelService.addRoom(transientHotel, testRoom1));

        Hotel ghostHotel = new Hotel("Ghost Hotel", "Address");
        ghostHotel.setHotelId(999);
        assertThrows(IllegalArgumentException.class, () -> hotelService.addRoom(ghostHotel, testRoom1));
    }

    @Test
    @DisplayName("Add room rejects transient room (ID <= 0 or not found in DB)")
    void testAddRoom_RejectsTransientRoom() {
        Room transientRoom = new Room("R999", 2, BigDecimal.TEN, RoomStatus.AVAILABLE);
        transientRoom.setRoomId(0);
        assertThrows(IllegalArgumentException.class, () -> hotelService.addRoom(testHotel, transientRoom));

        Room ghostRoom = new Room("R998", 2, BigDecimal.TEN, RoomStatus.AVAILABLE);
        ghostRoom.setRoomId(998);
        assertThrows(IllegalArgumentException.class, () -> hotelService.addRoom(testHotel, ghostRoom));
    }

    @Test
    @DisplayName("Add room rejects duplicate room assignment to same hotel")
    void testAddRoom_RejectsDuplicateAssignment() {
        hotelService.addRoom(1, testRoom1);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> hotelService.addRoom(1, testRoom1));
        assertTrue(ex.getMessage().contains("already assigned"));
    }

    @Test
    @DisplayName("Add room rejects assigning room that already belongs to another hotel")
    void testAddRoom_RejectsRoomOwnedByAnotherHotel() {
        Hotel anotherHotel = new Hotel("Seaside Inn", "Alexandria");
        anotherHotel.setHotelId(2);
        fakeHotelDAO.save(anotherHotel);

        hotelService.addRoom(anotherHotel, testRoom1);

        // Attempting to add testRoom1 to testHotel (ID 1) must be rejected
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> hotelService.addRoom(1, testRoom1));
        assertTrue(ex.getMessage().contains("already belongs to Hotel ID 2"));
    }

    @Test
    @DisplayName("Remove associated room detaches room without deleting room entity")
    void testRemoveRoom_Success() {
        hotelService.addRoom(1, testRoom1);
        assertEquals(1, hotelService.getRooms(1).size());

        hotelService.removeRoom(1, 101);

        assertNull(testRoom1.getHotel(), "Room's hotel reference must be detached (null)");
        assertEquals(0, hotelService.getRooms(1).size());
        assertNotNull(fakeRoomDAO.findById(101), "Room entity must NOT be deleted from roomDAO");
    }

    @Test
    @DisplayName("Remove room rejects room not belonging to hotel")
    void testRemoveRoom_RejectsNotAssociated() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> hotelService.removeRoom(1, 102));
        assertTrue(ex.getMessage().contains("not associated"));
    }

    @Test
    @DisplayName("Remove room rejects detachment when active or future bookings exist (without 5-year limit)")
    void testRemoveRoom_RejectsWhenActiveBookingsExist() {
        hotelService.addRoom(1, testRoom1);
        fakeBookingDAO.hasActiveBookingsResult = true; // Simulate active/future booking

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> hotelService.removeRoom(1, 101));
        assertTrue(ex.getMessage().contains("active or future bookings"));
    }

    @Test
    @DisplayName("Update hotel details updates name and address and rejects duplicates")
    void testUpdateHotelDetails() {
        hotelService.updateHotelDetails(1, "Grand Palace", "New Address");

        Hotel updated = hotelService.getHotelById(1);
        assertEquals("Grand Palace", updated.getName());
        assertEquals("New Address", updated.getAddress());

        // Reject blank updates
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(1, "", "Valid"));
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(1, "Valid", ""));
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(0, "Valid", "Valid"));
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(-1, "Valid", "Valid"));
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(999, "Valid", "Valid"));

        // Reject duplicate name with another hotel
        Hotel secondHotel = new Hotel("Second Hotel", "Address 2");
        secondHotel.setHotelId(2);
        fakeHotelDAO.save(secondHotel);
        assertThrows(IllegalArgumentException.class, () -> hotelService.updateHotelDetails(2, "Grand Palace", "New Address"));
    }

    @Test
    @DisplayName("getHotelById returns hotel or null, and rejects non-positive ID")
    void testGetHotelById() {
        Hotel found = hotelService.getHotelById(1);
        assertNotNull(found);
        assertEquals("Grand Royal", found.getName());

        assertNull(hotelService.getHotelById(999));
        assertThrows(IllegalArgumentException.class, () -> hotelService.getHotelById(0));
        assertThrows(IllegalArgumentException.class, () -> hotelService.getHotelById(-5));
    }

    @Test
    @DisplayName("getAllHotels returns all hotels from repository")
    void testGetAllHotels() {
        List<Hotel> list = hotelService.getAllHotels();
        assertEquals(1, list.size());

        Hotel secondHotel = new Hotel("Second Hotel", "Address 2");
        secondHotel.setHotelId(2);
        fakeHotelDAO.save(secondHotel);

        assertEquals(2, hotelService.getAllHotels().size());
    }

    @Test
    @DisplayName("deleteHotel deletes empty hotel and rejects hotel with rooms or invalid ID")
    void testDeleteHotel() {
        // Non-positive ID
        assertThrows(IllegalArgumentException.class, () -> hotelService.deleteHotel(0));
        assertThrows(IllegalArgumentException.class, () -> hotelService.deleteHotel(-1));

        // Non-existent hotel
        assertThrows(IllegalArgumentException.class, () -> hotelService.deleteHotel(999));

        // Hotel with room cannot be deleted
        hotelService.addRoom(1, testRoom1);
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> hotelService.deleteHotel(1));
        assertTrue(ex.getMessage().contains("still contains 1 rooms"));

        // Detach room, then deletion succeeds
        hotelService.removeRoom(1, 101);
        hotelService.deleteHotel(1);
        assertNull(fakeHotelDAO.findById(1));
    }

    @Test
    @DisplayName("removeRoom rejects invalid IDs and non-existent entities")
    void testRemoveRoom_InvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> hotelService.removeRoom(0, 101));
        assertThrows(IllegalArgumentException.class, () -> hotelService.removeRoom(1, 0));
        assertThrows(IllegalArgumentException.class, () -> hotelService.removeRoom(999, 101));
        assertThrows(IllegalArgumentException.class, () -> hotelService.removeRoom(1, 999));
    }

    @Test
    @DisplayName("getRooms rejects non-positive ID and non-existent hotel")
    void testGetRooms_Validation() {
        assertThrows(IllegalArgumentException.class, () -> hotelService.getRooms(0));
        assertThrows(IllegalArgumentException.class, () -> hotelService.getRooms(-1));
        assertThrows(IllegalArgumentException.class, () -> hotelService.getRooms(999));
    }

    @Test
    @DisplayName("findAvailableRooms validates input parameters and dates")
    void testFindAvailableRooms_DateValidation() {
        LocalDate checkIn = LocalDate.now().plusDays(5);
        LocalDate checkOut = LocalDate.now().plusDays(10);

        // Invalid hotel ID
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(0, null, checkIn, checkOut));
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(999, null, checkIn, checkOut));

        // Null dates
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, null, null, checkOut));
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, null, checkIn, null));

        // checkIn not before checkOut
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, null, checkOut, checkIn));
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, null, checkIn, checkIn));

        // checkIn in the past
        LocalDate pastCheckIn = LocalDate.now().minusDays(1);
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, null, pastCheckIn, checkOut));
    }

    @Test
    @DisplayName("Retrieve hotel rooms returns only rooms belonging to that hotel")
    void testGetRooms() {
        hotelService.addRoom(1, testRoom1);

        List<Room> rooms = hotelService.getRooms(1);
        assertEquals(1, rooms.size());
        assertEquals("R101", rooms.get(0).getRoomNumber());
    }

    @Test
    @DisplayName("findAvailableRooms filters by date range, RoomType ID, and excludes OCCUPIED, MAINTENANCE, and conflicting bookings")
    void testFindAvailableRooms() {
        RoomType standardType = new RoomType("Standard", "Standard Room", 2, BigDecimal.valueOf(100.00));
        standardType.setRoomTypeId(10);
        fakeRoomTypeDAO.save(standardType);
        testRoom1.setRoomType(standardType);

        RoomType deluxeType = new RoomType("Deluxe", "Deluxe Room", 3, BigDecimal.valueOf(200.00));
        deluxeType.setRoomTypeId(20);
        fakeRoomTypeDAO.save(deluxeType);
        testRoom2.setRoomType(deluxeType);

        Room occupiedRoom = new Room("R103", 2, BigDecimal.valueOf(120.00), RoomStatus.OCCUPIED);
        occupiedRoom.setRoomId(103);
        occupiedRoom.setRoomType(standardType);
        fakeRoomDAO.save(occupiedRoom);

        Room maintenanceRoom = new Room("R104", 2, BigDecimal.valueOf(120.00), RoomStatus.MAINTENANCE);
        maintenanceRoom.setRoomId(104);
        maintenanceRoom.setRoomType(standardType);
        fakeRoomDAO.save(maintenanceRoom);

        hotelService.addRoom(1, testRoom1);
        hotelService.addRoom(1, testRoom2);
        hotelService.addRoom(1, occupiedRoom);
        hotelService.addRoom(1, maintenanceRoom);

        LocalDate checkIn = LocalDate.now().plusDays(10);
        LocalDate checkOut = LocalDate.now().plusDays(15);

        // Case 1: Search all available rooms in hotel (should exclude OCCUPIED & MAINTENANCE)
        List<Room> availableAll = hotelService.findAvailableRooms(1, null, checkIn, checkOut);
        assertEquals(2, availableAll.size());
        assertTrue(availableAll.contains(testRoom1));
        assertTrue(availableAll.contains(testRoom2));
        assertFalse(availableAll.contains(occupiedRoom));
        assertFalse(availableAll.contains(maintenanceRoom));

        // Case 2: Filter by RoomType (standardType only)
        List<Room> availableStandard = hotelService.findAvailableRooms(1, standardType, checkIn, checkOut);
        assertEquals(1, availableStandard.size());
        assertTrue(availableStandard.contains(testRoom1));

        // Case 3: Conflicting booking on testRoom1
        fakeBookingDAO.conflictRoomId = 101;
        List<Room> availableWithConflict = hotelService.findAvailableRooms(1, null, checkIn, checkOut);
        assertEquals(1, availableWithConflict.size());
        assertFalse(availableWithConflict.contains(testRoom1), "Room 101 has overlap conflict and must be excluded");
        assertTrue(availableWithConflict.contains(testRoom2));
    }

    @Test
    @DisplayName("findAvailableRooms rejects transient or non-existent RoomType")
    void testFindAvailableRooms_RejectsNonexistentOrTransientRoomType() {
        LocalDate checkIn = LocalDate.now().plusDays(1);
        LocalDate checkOut = LocalDate.now().plusDays(3);

        RoomType transientType = new RoomType("Transient", "Desc", 2, BigDecimal.TEN);
        transientType.setRoomTypeId(0);
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, transientType, checkIn, checkOut));

        RoomType ghostType = new RoomType("Ghost", "Desc", 2, BigDecimal.TEN);
        ghostType.setRoomTypeId(999);
        assertThrows(IllegalArgumentException.class, () -> hotelService.findAvailableRooms(1, ghostType, checkIn, checkOut));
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
                if (item instanceof Hotel && ((Hotel) item).getHotelId() == id) {
                    return item;
                }
                if (item instanceof Room && ((Room) item).getRoomId() == id) {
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
        boolean overlapResult = false;
        int conflictRoomId = -1;
        boolean hasActiveBookingsResult = false;
        boolean hasBookingHistoryResult = false;

        @Override
        public void save(com.hotel.model.Booking entity) {}
        @Override
        public com.hotel.model.Booking findById(int id) { return null; }
        @Override
        public List<com.hotel.model.Booking> findAll() { return new ArrayList<>(); }
        @Override
        public com.hotel.model.Booking update(com.hotel.model.Booking entity) { return entity; }
        @Override
        public void deleteById(int id) {}

        @Override
        public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
            if (roomId == conflictRoomId) {
                return true;
            }
            return overlapResult;
        }

        @Override
        public boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate) {
            return hasActiveBookingsResult;
        }

        @Override
        public boolean hasBookingHistory(int roomId) {
            return hasBookingHistoryResult;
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
