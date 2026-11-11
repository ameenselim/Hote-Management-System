package com.hotel.integration;

import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for RoomTypeService against SQL Server (HotelDB).
 * Tests all 8 public methods with real database persistence, entity relationships,
 * and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RoomTypeServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static RoomType sharedRoomType;
    private static Room assignedRoom;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createRoomType
    @Test
    @Order(1)
    @DisplayName("createRoomType: persists new RoomType in HotelDB with generated ID")
    void testCreateRoomType_Success() {
        String typeName = IntegrationTestHelper.unique("DeluxeSuite");
        RoomType rt = new RoomType(typeName, "Spacious suite with balcony", 4, BigDecimal.valueOf(350.00));

        helper.roomTypeService.createRoomType(rt);
        helper.trackRoomType(rt.getRoomTypeId());

        assertTrue(rt.getRoomTypeId() > 0, "Persisted RoomType must have auto-generated positive ID");
        sharedRoomType = rt;

        // Verify retrieval from real database via DAO
        RoomType reloaded = helper.roomTypeDAO.findById(rt.getRoomTypeId());
        assertNotNull(reloaded, "RoomType must exist in HotelDB");
        assertEquals(typeName, reloaded.getName());
        assertEquals(4, reloaded.getMaxCapacity());
        assertEquals(0, BigDecimal.valueOf(350.00).compareTo(reloaded.getBasePrice()));
    }

    @Test
    @Order(2)
    @DisplayName("createRoomType: validates null, blank name, non-positive capacity, negative price, duplicate name")
    void testCreateRoomType_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(null));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("", "Desc", 2, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("   ", "Desc", 2, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("Type", "Desc", 0, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("Type", "Desc", -1, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("Type", "Desc", 2, null)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(new RoomType("Type", "Desc", 2, BigDecimal.valueOf(-5))));

        // Duplicate name in real DB
        RoomType duplicate = new RoomType(sharedRoomType.getName(), "Different Desc", 2, BigDecimal.valueOf(100.00));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.createRoomType(duplicate));
    }

    // 2. getRoomTypeById
    @Test
    @Order(3)
    @DisplayName("getRoomTypeById: retrieves RoomType from HotelDB and validates positive ID")
    void testGetRoomTypeById() {
        RoomType found = helper.roomTypeService.getRoomTypeById(sharedRoomType.getRoomTypeId());
        assertNotNull(found);
        assertEquals(sharedRoomType.getName(), found.getName());

        assertNull(helper.roomTypeService.getRoomTypeById(999999));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.getRoomTypeById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.getRoomTypeById(-1));
    }

    // 3. getAllRoomTypes
    @Test
    @Order(4)
    @DisplayName("getAllRoomTypes: retrieves all RoomTypes from HotelDB")
    void testGetAllRoomTypes() {
        List<RoomType> all = helper.roomTypeService.getAllRoomTypes();
        assertNotNull(all);
        assertFalse(all.isEmpty());
        assertTrue(all.stream().anyMatch(rt -> rt.getRoomTypeId() == sharedRoomType.getRoomTypeId()));
    }

    // 4. updateBasePrice
    @Test
    @Order(5)
    @DisplayName("updateBasePrice: updates price in HotelDB and validates non-negative")
    void testUpdateBasePrice() {
        BigDecimal newPrice = BigDecimal.valueOf(399.99);
        RoomType updated = helper.roomTypeService.updateBasePrice(sharedRoomType.getRoomTypeId(), newPrice);
        assertNotNull(updated);
        assertEquals(0, newPrice.compareTo(updated.getBasePrice()));

        // Verify persistence in DB
        RoomType reloaded = helper.roomTypeDAO.findById(sharedRoomType.getRoomTypeId());
        assertNotNull(reloaded);
        assertEquals(0, newPrice.compareTo(reloaded.getBasePrice()));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateBasePrice(sharedRoomType.getRoomTypeId(), null));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateBasePrice(sharedRoomType.getRoomTypeId(), BigDecimal.valueOf(-1.00)));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateBasePrice(0, newPrice));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateBasePrice(999999, newPrice));
    }

    // 5. updateDescription
    @Test
    @Order(6)
    @DisplayName("updateDescription: updates description in HotelDB and supports null description")
    void testUpdateDescription() {
        String newDesc = "Updated penthouse suite with private pool";
        RoomType updated = helper.roomTypeService.updateDescription(sharedRoomType.getRoomTypeId(), newDesc);
        assertNotNull(updated);
        assertEquals(newDesc, updated.getDescription());

        // Null description
        RoomType nullDescUpdated = helper.roomTypeService.updateDescription(sharedRoomType.getRoomTypeId(), null);
        assertNotNull(nullDescUpdated);
        assertNull(nullDescUpdated.getDescription());

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateDescription(0, "Desc"));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateDescription(999999, "Desc"));
    }

    // 6. updateMaxCapacity and getRoomsOfType
    @Test
    @Order(7)
    @DisplayName("updateMaxCapacity & getRoomsOfType: enforces capacity rule against assigned Rooms")
    void testUpdateMaxCapacityAndGetRoomsOfType() {
        // Create Room of this RoomType with capacity 3
        String roomNumber = IntegrationTestHelper.unique("R_RT");
        Room room = new Room(roomNumber, 3, BigDecimal.valueOf(300.00), RoomStatus.AVAILABLE);
        room.setRoomType(sharedRoomType);
        helper.roomService.createRoom(room);
        helper.trackRoom(room.getRoomId());
        assignedRoom = room;

        // Verify getRoomsOfType finds this room in DB
        List<Room> rooms = helper.roomTypeService.getRoomsOfType(sharedRoomType.getRoomTypeId());
        assertNotNull(rooms);
        assertTrue(rooms.stream().anyMatch(r -> r.getRoomId() == room.getRoomId()));

        // updateMaxCapacity to 5 succeeds (5 >= 3)
        RoomType updated = helper.roomTypeService.updateMaxCapacity(sharedRoomType.getRoomTypeId(), 5);
        assertNotNull(updated);
        assertEquals(5, updated.getMaxCapacity());

        // updateMaxCapacity to 2 MUST FAIL because assignedRoom has capacity 3
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.roomTypeService.updateMaxCapacity(sharedRoomType.getRoomTypeId(), 2));
        assertTrue(ex.getMessage().contains("Cannot reduce maxCapacity"));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateMaxCapacity(sharedRoomType.getRoomTypeId(), 0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateMaxCapacity(sharedRoomType.getRoomTypeId(), -1));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateMaxCapacity(0, 5));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.updateMaxCapacity(999999, 5));

        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.getRoomsOfType(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.getRoomsOfType(999999));
    }

    // 7. deleteRoomType
    @Test
    @Order(8)
    @DisplayName("deleteRoomType: rejects deletion when rooms assigned; deletes successfully when unreferenced")
    void testDeleteRoomType() {
        // Deletion must fail while assignedRoom exists with this RoomType
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.roomTypeService.deleteRoomType(sharedRoomType.getRoomTypeId()));
        assertTrue(ex.getMessage().contains("currently assigned"));

        // Delete assigned room first
        helper.roomService.deleteRoom(assignedRoom.getRoomId());

        // Now deletion of RoomType succeeds
        helper.roomTypeService.deleteRoomType(sharedRoomType.getRoomTypeId());
        assertNull(helper.roomTypeDAO.findById(sharedRoomType.getRoomTypeId()), "RoomType must be deleted from HotelDB");

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.deleteRoomType(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roomTypeService.deleteRoomType(999999));
    }
}

