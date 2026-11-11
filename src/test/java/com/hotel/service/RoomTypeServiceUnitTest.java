package com.hotel.service;

import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Room;
import com.hotel.model.RoomType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoomTypeServiceUnitTest {

    private FakeGenericDAO<RoomType> fakeRoomTypeDAO;
    private FakeGenericDAO<Room> fakeRoomDAO;
    private RoomTypeService roomTypeService;

    private RoomType suiteType;

    @BeforeEach
    void setUp() {
        fakeRoomTypeDAO = new FakeGenericDAO<>();
        fakeRoomDAO = new FakeGenericDAO<>();
        roomTypeService = new RoomTypeService(fakeRoomTypeDAO, fakeRoomDAO);

        suiteType = new RoomType("Suite", "Luxury suite with balcony", 4, BigDecimal.valueOf(350.00));
        suiteType.setRoomTypeId(1);
        fakeRoomTypeDAO.save(suiteType);
    }

    @Test
    @DisplayName("Create valid RoomType succeeds and persists")
    void testCreateValidRoomType() {
        RoomType rt = new RoomType("Deluxe", "Spacious room with king bed", 3, BigDecimal.valueOf(220.00));
        roomTypeService.createRoomType(rt);

        assertEquals(2, fakeRoomTypeDAO.findAll().size());
        assertEquals("Deluxe", rt.getName());
        assertEquals(3, rt.getMaxCapacity());
    }

    @Test
    @DisplayName("Create RoomType rejects null, blank name, non-positive maxCapacity, or negative basePrice")
    void testCreateRoomType_RejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(null));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("", "Desc", 2, BigDecimal.valueOf(100.00))));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("   ", "Desc", 2, BigDecimal.valueOf(100.00))));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("Type", "Desc", 0, BigDecimal.valueOf(100.00))));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("Type", "Desc", -1, BigDecimal.valueOf(100.00))));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("Type", "Desc", 2, null)));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(new RoomType("Type", "Desc", 2, BigDecimal.valueOf(-5.00))));
    }

    @Test
    @DisplayName("Create RoomType rejects duplicate name")
    void testCreateRoomType_RejectsDuplicateName() {
        RoomType duplicate = new RoomType("suite", "Different desc", 4, BigDecimal.valueOf(400.00));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> roomTypeService.createRoomType(duplicate));
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Update basePrice updates catalog price and rejects null/negative values and invalid IDs")
    void testUpdateBasePrice() {
        roomTypeService.updateBasePrice(1, BigDecimal.valueOf(399.99));
        assertEquals(BigDecimal.valueOf(399.99), suiteType.getBasePrice());

        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateBasePrice(0, BigDecimal.valueOf(100.00)));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateBasePrice(-1, BigDecimal.valueOf(100.00)));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateBasePrice(1, null));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateBasePrice(1, BigDecimal.valueOf(-1.00)));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateBasePrice(999, BigDecimal.valueOf(100.00)));
    }

    @Test
    @DisplayName("Update description updates only description field and handles null and invalid IDs")
    void testUpdateDescription() {
        roomTypeService.updateDescription(1, "Updated luxury description");
        assertEquals("Updated luxury description", suiteType.getDescription());
        assertEquals(4, suiteType.getMaxCapacity());

        // Null description is allowed and sets null
        roomTypeService.updateDescription(1, null);
        assertNull(suiteType.getDescription());

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateDescription(0, "Desc"));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateDescription(-1, "Desc"));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateDescription(999, "Desc"));
    }

    @Test
    @DisplayName("getRoomTypeById returns room type or null, and rejects non-positive ID")
    void testGetRoomTypeById() {
        RoomType found = roomTypeService.getRoomTypeById(1);
        assertNotNull(found);
        assertEquals("Suite", found.getName());

        assertNull(roomTypeService.getRoomTypeById(999));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.getRoomTypeById(0));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.getRoomTypeById(-1));
    }

    @Test
    @DisplayName("getAllRoomTypes returns all room types")
    void testGetAllRoomTypes() {
        assertEquals(1, roomTypeService.getAllRoomTypes().size());
        RoomType rt2 = new RoomType("Single", "Single bed", 1, BigDecimal.valueOf(80.00));
        rt2.setRoomTypeId(2);
        fakeRoomTypeDAO.save(rt2);

        assertEquals(2, roomTypeService.getAllRoomTypes().size());
    }

    @Test
    @DisplayName("updateMaxCapacity rejects non-existent and non-positive IDs")
    void testUpdateMaxCapacity_InvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateMaxCapacity(0, 5));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateMaxCapacity(-1, 5));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateMaxCapacity(999, 5));
    }

    @Test
    @DisplayName("getRoomsOfType rejects invalid IDs and non-existent room types")
    void testGetRoomsOfType_Validation() {
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.getRoomsOfType(0));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.getRoomsOfType(-1));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.getRoomsOfType(999));
    }

    @Test
    @DisplayName("deleteRoomType rejects invalid and non-existent IDs")
    void testDeleteRoomType_InvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.deleteRoomType(0));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.deleteRoomType(-1));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.deleteRoomType(999));
    }

    @Test
    @DisplayName("Update maxCapacity succeeds when valid and rejects non-positive")
    void testUpdateMaxCapacity_Success() {
        roomTypeService.updateMaxCapacity(1, 5);
        assertEquals(5, suiteType.getMaxCapacity());

        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateMaxCapacity(1, 0));
        assertThrows(IllegalArgumentException.class, () -> roomTypeService.updateMaxCapacity(1, -2));
    }

    @Test
    @DisplayName("Update maxCapacity rejects lowering capacity below existing assigned Room capacity")
    void testUpdateMaxCapacity_RejectsLowerThanExistingRoomCapacity() {
        Room room = new Room("R301", 4, BigDecimal.valueOf(350.00), RoomStatus.AVAILABLE);
        room.setRoomId(301);
        room.setRoomType(suiteType);
        fakeRoomDAO.save(room);

        // Attempting to lower RoomType maxCapacity to 3 when room R301 has capacity 4 must throw IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomTypeService.updateMaxCapacity(1, 3));
        assertTrue(ex.getMessage().contains("Cannot reduce maxCapacity"));
    }

    @Test
    @DisplayName("getRoomsOfType returns all rooms belonging to specified RoomType")
    void testGetRoomsOfType() {
        Room r1 = new Room("R301", 4, BigDecimal.valueOf(350.00), RoomStatus.AVAILABLE);
        r1.setRoomId(301);
        r1.setRoomType(suiteType);
        fakeRoomDAO.save(r1);

        Room r2 = new Room("R302", 4, BigDecimal.valueOf(350.00), RoomStatus.AVAILABLE);
        r2.setRoomId(302);
        r2.setRoomType(suiteType);
        fakeRoomDAO.save(r2);

        List<Room> rooms = roomTypeService.getRoomsOfType(1);
        assertEquals(2, rooms.size());
    }

    @Test
    @DisplayName("Delete RoomType rejects deletion if rooms are still assigned to it")
    void testDeleteRoomType_RejectsWhenReferencedByRooms() {
        Room r1 = new Room("R301", 4, BigDecimal.valueOf(350.00), RoomStatus.AVAILABLE);
        r1.setRoomId(301);
        r1.setRoomType(suiteType);
        fakeRoomDAO.save(r1);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roomTypeService.deleteRoomType(1));
        assertTrue(ex.getMessage().contains("rooms are currently assigned"));
    }

    @Test
    @DisplayName("Delete RoomType succeeds when no rooms are assigned")
    void testDeleteRoomType_Success() {
        roomTypeService.deleteRoomType(1);
        assertNull(fakeRoomTypeDAO.findById(1));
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
                if (item instanceof RoomType && ((RoomType) item).getRoomTypeId() == id) {
                    return item;
                }
                if (item instanceof Room && ((Room) item).getRoomId() == id) {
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
}
