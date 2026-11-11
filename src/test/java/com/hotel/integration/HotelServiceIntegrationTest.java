package com.hotel.integration;

import com.hotel.model.Hotel;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for HotelService against SQL Server (HotelDB).
 * Tests all 10 public methods with real database persistence, entity relationships,
 * and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class HotelServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Hotel sharedHotel;
    private static Room sharedRoom;
    private static RoomType sharedRoomType;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createHotel
    @Test
    @Order(1)
    @DisplayName("createHotel: persists new Hotel in HotelDB with generated ID")
    void testCreateHotel_Success() {
        String hotelName = IntegrationTestHelper.unique("Hotel");
        Hotel hotel = new Hotel(hotelName, "100 Corniche St, Alexandria");

        helper.hotelService.createHotel(hotel);
        helper.trackHotel(hotel.getHotelId());

        assertTrue(hotel.getHotelId() > 0, "Persisted Hotel must have auto-generated positive ID");
        sharedHotel = hotel;

        // Verify retrieval from real database via DAO
        Hotel reloaded = helper.hotelDAO.findById(hotel.getHotelId());
        assertNotNull(reloaded, "Hotel must exist in HotelDB");
        assertEquals(hotelName, reloaded.getName());
        assertEquals("100 Corniche St, Alexandria", reloaded.getAddress());
    }

    @Test
    @Order(2)
    @DisplayName("createHotel: rejects null hotel, blank fields, and duplicate name in real DB")
    void testCreateHotel_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.createHotel(null));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.createHotel(new Hotel("", "Address")));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.createHotel(new Hotel("   ", "Address")));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.createHotel(new Hotel("Name", "")));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.createHotel(new Hotel("Name", "   ")));

        // Duplicate name in real DB
        Hotel duplicate = new Hotel(sharedHotel.getName(), "Different Address");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.createHotel(duplicate));
        assertTrue(ex.getMessage().contains("already exists"));
    }

    // 2. getHotelById
    @Test
    @Order(3)
    @DisplayName("getHotelById: retrieves persisted Hotel from HotelDB and validates IDs")
    void testGetHotelById() {
        Hotel found = helper.hotelService.getHotelById(sharedHotel.getHotelId());
        assertNotNull(found);
        assertEquals(sharedHotel.getName(), found.getName());

        assertNull(helper.hotelService.getHotelById(999999));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.getHotelById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.getHotelById(-1));
    }

    // 3. getAllHotels
    @Test
    @Order(4)
    @DisplayName("getAllHotels: returns all hotels from HotelDB including test-created hotel")
    void testGetAllHotels() {
        List<Hotel> all = helper.hotelService.getAllHotels();
        assertNotNull(all);
        assertFalse(all.isEmpty(), "HotelDB must contain at least the test hotel");
        assertTrue(all.stream().anyMatch(h -> h.getHotelId() == sharedHotel.getHotelId()));
    }

    // 4. updateHotelDetails
    @Test
    @Order(5)
    @DisplayName("updateHotelDetails: updates name/address in HotelDB and rejects collisions")
    void testUpdateHotelDetails() {
        String updatedName = IntegrationTestHelper.unique("HotelUpdated");
        String updatedAddress = "200 Updated St, Cairo";

        Hotel updated = helper.hotelService.updateHotelDetails(sharedHotel.getHotelId(), updatedName, updatedAddress);
        assertNotNull(updated);
        assertEquals(updatedName, updated.getName());
        assertEquals(updatedAddress, updated.getAddress());

        // Verify real database record
        Hotel reloaded = helper.hotelDAO.findById(sharedHotel.getHotelId());
        assertNotNull(reloaded);
        assertEquals(updatedName, reloaded.getName());
        assertEquals(updatedAddress, reloaded.getAddress());

        // Create second hotel to test collision
        Hotel secondHotel = new Hotel(IntegrationTestHelper.unique("Hotel2"), "Addr2");
        helper.hotelService.createHotel(secondHotel);
        helper.trackHotel(secondHotel.getHotelId());

        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.updateHotelDetails(secondHotel.getHotelId(), updatedName, "New Addr"));

        // Validation errors
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.updateHotelDetails(0, "Name", "Addr"));
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.updateHotelDetails(999999, "Name", "Addr"));
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.updateHotelDetails(sharedHotel.getHotelId(), "", "Addr"));
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.updateHotelDetails(sharedHotel.getHotelId(), "Name", ""));
    }

    // 5. addRoom(int, Room) and addRoom(Hotel, Room)
    @Test
    @Order(6)
    @DisplayName("addRoom: assigns Room to Hotel and verifies real database foreign key")
    void testAddRoom_RealDatabaseRelationship() {
        // Create RoomType
        RoomType rt = new RoomType(IntegrationTestHelper.unique("Type"), "Suite room type", 4, BigDecimal.valueOf(300.00));
        helper.roomTypeService.createRoomType(rt);
        helper.trackRoomType(rt.getRoomTypeId());
        sharedRoomType = rt;

        // Create Room
        String roomNumber = IntegrationTestHelper.unique("R");
        Room room = new Room(roomNumber, 2, BigDecimal.valueOf(250.00), RoomStatus.AVAILABLE);
        helper.roomService.createRoom(room);
        helper.trackRoom(room.getRoomId());
        sharedRoom = room;

        // Add Room to Hotel using (int, Room) overload
        helper.hotelService.addRoom(sharedHotel.getHotelId(), room);

        // Verify in database via DAO that room now has hotel_id set
        Room reloadedRoom = helper.roomDAO.findById(room.getRoomId());
        assertNotNull(reloadedRoom);
        assertNotNull(reloadedRoom.getHotel());
        assertEquals(sharedHotel.getHotelId(), reloadedRoom.getHotel().getHotelId());

        // Test overload (Hotel, Room) - duplicate assignment should fail
        assertThrows(IllegalStateException.class, () -> helper.hotelService.addRoom(sharedHotel, room));
    }

    // 6. getRooms(int)
    @Test
    @Order(7)
    @DisplayName("getRooms: queries rooms for hotel from real database")
    void testGetRooms() {
        List<Room> rooms = helper.hotelService.getRooms(sharedHotel.getHotelId());
        assertNotNull(rooms);
        assertFalse(rooms.isEmpty());
        assertTrue(rooms.stream().anyMatch(r -> r.getRoomId() == sharedRoom.getRoomId()));

        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.getRooms(0));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.getRooms(999999));
    }

    // 7. findAvailableRooms
    @Test
    @Order(8)
    @DisplayName("findAvailableRooms: queries available rooms with date and RoomType filters")
    void testFindAvailableRooms() {
        LocalDate checkIn = LocalDate.now().plusDays(20);
        LocalDate checkOut = LocalDate.now().plusDays(25);

        List<Room> available = helper.hotelService.findAvailableRooms(sharedHotel.getHotelId(), null, checkIn, checkOut);
        assertNotNull(available);
        assertTrue(available.stream().anyMatch(r -> r.getRoomId() == sharedRoom.getRoomId()));

        // Invalid date scenarios
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.findAvailableRooms(sharedHotel.getHotelId(), null, null, checkOut));
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.findAvailableRooms(sharedHotel.getHotelId(), null, checkOut, checkIn));
        assertThrows(IllegalArgumentException.class,
                () -> helper.hotelService.findAvailableRooms(sharedHotel.getHotelId(), null, LocalDate.now().minusDays(1), checkOut));
    }

    // 8. removeRoom(int, int)
    @Test
    @Order(9)
    @DisplayName("removeRoom: detaches Room from Hotel in HotelDB without deleting Room entity")
    void testRemoveRoom_Success() {
        helper.hotelService.removeRoom(sharedHotel.getHotelId(), sharedRoom.getRoomId());

        // Verify room still exists in DB but hotel_id is null
        Room reloadedRoom = helper.roomDAO.findById(sharedRoom.getRoomId());
        assertNotNull(reloadedRoom, "Room entity must not be deleted from DB");
        assertNull(reloadedRoom.getHotel(), "Room foreign key to hotel must be detached (null)");

        // Calling removeRoom again should fail because it's no longer associated
        assertThrows(IllegalStateException.class,
                () -> helper.hotelService.removeRoom(sharedHotel.getHotelId(), sharedRoom.getRoomId()));
    }

    // 9. deleteHotel(int)
    @Test
    @Order(10)
    @DisplayName("deleteHotel: rejects deletion when rooms assigned; deletes successfully when empty")
    void testDeleteHotel() {
        // Re-attach room to test deletion restriction
        helper.hotelService.addRoom(sharedHotel.getHotelId(), sharedRoom);

        // Deletion must be rejected because room is attached
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.hotelService.deleteHotel(sharedHotel.getHotelId()));
        assertTrue(ex.getMessage().contains("still contains"));

        // Detach room, then delete hotel
        helper.hotelService.removeRoom(sharedHotel.getHotelId(), sharedRoom.getRoomId());
        helper.hotelService.deleteHotel(sharedHotel.getHotelId());

        // Verify deleted from real DB
        assertNull(helper.hotelDAO.findById(sharedHotel.getHotelId()), "Hotel must be deleted from HotelDB");

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.deleteHotel(0));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.deleteHotel(-1));
        assertThrows(IllegalArgumentException.class, () -> helper.hotelService.deleteHotel(999999));
    }
}

