package com.hotel.integration;

import com.hotel.model.Hotel;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for RoomService against SQL Server (HotelDB).
 * Tests all 7 public methods with real database persistence, entity relationships,
 * and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RoomServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Hotel sharedHotel;
    private static RoomType sharedRoomType;
    private static Room sharedRoom;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();

        // Create shared Hotel and RoomType in real DB
        sharedHotel = new Hotel(IntegrationTestHelper.unique("RoomSvcHotel"), "Room Service Hotel Address");
        helper.hotelService.createHotel(sharedHotel);
        helper.trackHotel(sharedHotel.getHotelId());

        sharedRoomType = new RoomType(IntegrationTestHelper.unique("RoomSvcType"), "Type description", 4, BigDecimal.valueOf(200.00));
        helper.roomTypeService.createRoomType(sharedRoomType);
        helper.trackRoomType(sharedRoomType.getRoomTypeId());
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createRoom
    @Test
    @Order(1)
    @DisplayName("createRoom: persists Room in HotelDB with relations and price defaulting")
    void testCreateRoom_Success() {
        String roomNumber = IntegrationTestHelper.unique("R101");
        Room room = new Room(roomNumber, 2, BigDecimal.valueOf(180.00), RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);

        helper.roomService.createRoom(room);
        helper.trackRoom(room.getRoomId());

        assertTrue(room.getRoomId() > 0, "Persisted room must have auto-generated positive ID");
        sharedRoom = room;

        // Verify retrieval from real database via DAO
        Room reloaded = helper.roomDAO.findById(room.getRoomId());
        assertNotNull(reloaded);
        assertEquals(roomNumber, reloaded.getRoomNumber());
        assertEquals(2, reloaded.getCapacity());
        assertEquals(RoomStatus.AVAILABLE, reloaded.getRoomStatus());
        assertNotNull(reloaded.getHotel());
        assertEquals(sharedHotel.getHotelId(), reloaded.getHotel().getHotelId());
        assertNotNull(reloaded.getRoomType());
        assertEquals(sharedRoomType.getRoomTypeId(), reloaded.getRoomType().getRoomTypeId());

        // Price defaulting to RoomType.basePrice when price is null
        String roomNumber2 = IntegrationTestHelper.unique("R102");
        Room roomDefaultPrice = new Room(roomNumber2, 2, null, RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);
        helper.roomService.createRoom(roomDefaultPrice);
        helper.trackRoom(roomDefaultPrice.getRoomId());

        Room reloadedDefaultPrice = helper.roomDAO.findById(roomDefaultPrice.getRoomId());
        assertNotNull(reloadedDefaultPrice);
        assertEquals(0, sharedRoomType.getBasePrice().compareTo(reloadedDefaultPrice.getPrice()));
    }

    @Test
    @Order(2)
    @DisplayName("createRoom: validates duplicate room number, capacity limits, negative price, and invalid entities")
    void testCreateRoom_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(null));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(new Room("", 2, BigDecimal.TEN, RoomStatus.AVAILABLE)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(new Room("   ", 2, BigDecimal.TEN, RoomStatus.AVAILABLE)));

        // Duplicate room number in real DB
        Room duplicate = new Room(sharedRoom.getRoomNumber(), 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE);
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(duplicate));

        // Capacity > RoomType.maxCapacity (4)
        Room overCapacity = new Room(IntegrationTestHelper.unique("R_OVER"), 5, BigDecimal.TEN, RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(overCapacity));

        // Capacity <= 0
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(new Room(IntegrationTestHelper.unique("R_ZERO"), 0, BigDecimal.TEN, RoomStatus.AVAILABLE)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(new Room(IntegrationTestHelper.unique("R_NEG"), -1, BigDecimal.TEN, RoomStatus.AVAILABLE)));

        // Negative price
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.createRoom(new Room(IntegrationTestHelper.unique("R_NPRICE"), 2, BigDecimal.valueOf(-10), RoomStatus.AVAILABLE)));
    }

    // 2. getRoomById
    @Test
    @Order(3)
    @DisplayName("getRoomById: retrieves room from HotelDB and validates positive ID")
    void testGetRoomById() {
        Room found = helper.roomService.getRoomById(sharedRoom.getRoomId());
        assertNotNull(found);
        assertEquals(sharedRoom.getRoomNumber(), found.getRoomNumber());

        assertNull(helper.roomService.getRoomById(999999));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.getRoomById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.getRoomById(-1));
    }

    // 3. getAllRooms
    @Test
    @Order(4)
    @DisplayName("getAllRooms: retrieves all rooms from HotelDB including test-created room")
    void testGetAllRooms() {
        List<Room> all = helper.roomService.getAllRooms();
        assertNotNull(all);
        assertFalse(all.isEmpty(), "HotelDB must contain rooms");
        assertTrue(all.stream().anyMatch(r -> r.getRoomId() == sharedRoom.getRoomId()));
    }

    // 4. updateRoom
    @Test
    @Order(5)
    @DisplayName("updateRoom: updates room fields in HotelDB and preserves price when null")
    void testUpdateRoom() {
        String newNumber = IntegrationTestHelper.unique("R_UPD");
        BigDecimal newPrice = BigDecimal.valueOf(225.50);

        Room updatePayload = new Room(newNumber, 3, newPrice, RoomStatus.OCCUPIED, sharedHotel, sharedRoomType);
        updatePayload.setRoomId(sharedRoom.getRoomId());

        Room updated = helper.roomService.updateRoom(updatePayload);
        assertNotNull(updated);
        assertEquals(newNumber, updated.getRoomNumber());
        assertEquals(3, updated.getCapacity());
        assertEquals(RoomStatus.OCCUPIED, updated.getRoomStatus());

        // Verify in DB
        Room reloaded = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloaded);
        assertEquals(newNumber, reloaded.getRoomNumber());
        assertEquals(0, newPrice.compareTo(reloaded.getPrice()));

        // Update with null price preserves existing price
        Room updateNullPrice = new Room(newNumber, 3, null, RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);
        updateNullPrice.setRoomId(sharedRoom.getRoomId());
        helper.roomService.updateRoom(updateNullPrice);

        Room reloadedPreserved = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloadedPreserved);
        assertEquals(0, newPrice.compareTo(reloadedPreserved.getPrice()));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoom(null));
        Room invalidId = new Room("R", 2, BigDecimal.TEN, RoomStatus.AVAILABLE);
        invalidId.setRoomId(0);
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoom(invalidId));
        Room ghost = new Room("R", 2, BigDecimal.TEN, RoomStatus.AVAILABLE);
        ghost.setRoomId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoom(ghost));
    }

    // 5. updateRoomStatus
    @Test
    @Order(6)
    @DisplayName("updateRoomStatus: updates room status in HotelDB")
    void testUpdateRoomStatus() {
        helper.roomService.updateRoomStatus(sharedRoom.getRoomId(), RoomStatus.MAINTENANCE);
        Room reloaded = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloaded);
        assertEquals(RoomStatus.MAINTENANCE, reloaded.getRoomStatus());

        helper.roomService.updateRoomStatus(sharedRoom.getRoomId(), RoomStatus.AVAILABLE);
        Room reloaded2 = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloaded2);
        assertEquals(RoomStatus.AVAILABLE, reloaded2.getRoomStatus());

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomStatus(sharedRoom.getRoomId(), null));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomStatus(0, RoomStatus.AVAILABLE));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomStatus(999999, RoomStatus.AVAILABLE));
    }

    // 6. updateRoomPrice
    @Test
    @Order(7)
    @DisplayName("updateRoomPrice: updates room price in HotelDB and validates non-negative")
    void testUpdateRoomPrice() {
        BigDecimal updatedPrice = BigDecimal.valueOf(310.00);
        helper.roomService.updateRoomPrice(sharedRoom.getRoomId(), updatedPrice);

        Room reloaded = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloaded);
        assertEquals(0, updatedPrice.compareTo(reloaded.getPrice()));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomPrice(sharedRoom.getRoomId(), null));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomPrice(sharedRoom.getRoomId(), BigDecimal.valueOf(-5.00)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomPrice(0, updatedPrice));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.updateRoomPrice(999999, updatedPrice));
    }

    // 7. deleteRoom
    @Test
    @Order(8)
    @DisplayName("deleteRoom: protects room with booking history; deletes unreferenced room in HotelDB")
    void testDeleteRoom() {
        // Test referential integrity on pre-existing room with booking history (Room ID 1 or 2)
        // Must reject deletion and protect existing business records
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> helper.roomService.deleteRoom(1));
        assertTrue(ex.getMessage().contains("booking history"));
        assertNotNull(helper.roomDAO.findById(1), "Pre-existing Room 1 must NOT be deleted");

        // Delete test-created room without bookings
        int testRoomId = sharedRoom.getRoomId();
        helper.roomService.deleteRoom(testRoomId);
        assertNull(helper.roomDAO.findById(testRoomId), "Test room must be deleted from HotelDB");

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.deleteRoom(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.deleteRoom(-1));
        assertThrows(IllegalArgumentException.class, () -> helper.roomService.deleteRoom(999999));
    }
}

