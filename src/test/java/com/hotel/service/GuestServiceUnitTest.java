package com.hotel.service;

import com.hotel.Idao.IGuestDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingGuest;
import com.hotel.model.Guest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GuestServiceUnitTest {

    private FakeGuestDAO fakeGuestDAO;
    private FakeStayDAO fakeStayDAO;
    private GuestService guestService;

    @BeforeEach
    void setUp() {
        fakeGuestDAO = new FakeGuestDAO();
        fakeStayDAO = new FakeStayDAO();
        guestService = new GuestService(fakeGuestDAO, fakeStayDAO);
    }

    @Test
    @DisplayName("createGuest: saves guest with trimmed fields and validates unique national ID, email, phone")
    void testCreateGuest_SuccessAndUniqueness() {
        Guest guest1 = new Guest("  John  ", "  Doe  ", " 01011111111 ", " john@example.com ", " 12345678901234 ");
        guestService.createGuest(guest1);

        assertEquals("John", guest1.getFirstName());
        assertEquals("Doe", guest1.getLastName());
        assertEquals("01011111111", guest1.getPhone());
        assertEquals("john@example.com", guest1.getEmail());
        assertEquals("12345678901234", guest1.getNationalId());

        // Duplicate national ID rejected
        Guest dupNID = new Guest("Jane", "Doe", "01022222222", "jane@example.com", "12345678901234");
        assertThrows(IllegalStateException.class, () -> guestService.createGuest(dupNID));

        // Duplicate email rejected
        Guest dupEmail = new Guest("Jane", "Doe", "01022222222", "john@example.com", "99999999999999");
        assertThrows(IllegalStateException.class, () -> guestService.createGuest(dupEmail));

        // Duplicate phone rejected
        Guest dupPhone = new Guest("Jane", "Doe", "01011111111", "jane@example.com", "99999999999999");
        assertThrows(IllegalStateException.class, () -> guestService.createGuest(dupPhone));
    }

    @Test
    @DisplayName("createGuest: rejects guest with missing both first and last name")
    void testCreateGuest_ValidationRejectsBlankNames() {
        Guest noName = new Guest("", "   ", "01011111111", "email@example.com", "12345");
        assertThrows(IllegalArgumentException.class, () -> guestService.createGuest(noName));
    }

    @Test
    @DisplayName("updateGuest: modifies existing entity in place and preserves booking associations")
    void testUpdateGuest_PreservesBookingAssociations() {
        Guest guest = new Guest("Alice", "Smith", "01012345678", "alice@example.com", "NID1001",
                LocalDate.of(1990, 5, 15), "Egyptian", "123 Nile St");
        guestService.createGuest(guest);
        int guestId = guest.getGuestId();

        // Simulate booking associations on the persisted guest
        BookingGuest bg = new BookingGuest(new Booking(), guest, "PRIMARY_GUEST");
        guest.getBookingGuests().add(bg);

        // Caller supplies updated detached object
        Guest updatePayload = new Guest("Alice Updated", "Smithson", "01099999999", "alice_new@example.com", "NID1001",
                LocalDate.of(1990, 5, 15), "Egyptian", "456 Cairo St");
        updatePayload.setGuestId(guestId);

        Guest updated = guestService.updateGuest(updatePayload);

        // Verify that the existing managed entity was updated
        assertSame(guest, updated);
        assertEquals("Alice Updated", guest.getFirstName());
        assertEquals("Smithson", guest.getLastName());
        assertEquals("01099999999", guest.getPhone());
        assertEquals("alice_new@example.com", guest.getEmail());
        assertEquals("456 Cairo St", guest.getAddress());

        // Booking associations MUST NOT be cleared
        assertEquals(1, guest.getBookingGuests().size(), "Booking associations must remain intact");
        assertSame(bg, guest.getBookingGuests().get(0));
    }

    @Test
    @DisplayName("getGuest lookups by ID, NationalId, Email, Phone, and getAllGuests")
    void testGuestLookups() {
        Guest guest = new Guest("David", "Miller", "01044444444", "david@example.com", "NID4004");
        guestService.createGuest(guest);
        int guestId = guest.getGuestId();

        // by ID
        assertEquals(guest, guestService.getGuestById(guestId));
        assertNull(guestService.getGuestById(999));
        assertThrows(IllegalArgumentException.class, () -> guestService.getGuestById(0));
        assertThrows(IllegalArgumentException.class, () -> guestService.getGuestById(-1));

        // by National ID
        assertEquals(guest, guestService.getGuestByNationalId("NID4004"));
        assertNull(guestService.getGuestByNationalId(null));
        assertNull(guestService.getGuestByNationalId(""));
        assertNull(guestService.getGuestByNationalId("NONE"));

        // by Email
        assertEquals(guest, guestService.getGuestByEmail("david@example.com"));
        assertNull(guestService.getGuestByEmail(null));
        assertNull(guestService.getGuestByEmail(""));
        assertNull(guestService.getGuestByEmail("none@example.com"));

        // by Phone
        assertEquals(guest, guestService.getGuestByPhone("01044444444"));
        assertNull(guestService.getGuestByPhone(null));
        assertNull(guestService.getGuestByPhone(""));
        assertNull(guestService.getGuestByPhone("0000"));

        // getAllGuests
        assertEquals(1, guestService.getAllGuests().size());
    }

    @Test
    @DisplayName("createGuest, updateGuest, deleteGuest: validation of invalid arguments")
    void testValidationErrors() {
        assertThrows(IllegalArgumentException.class, () -> guestService.createGuest(null));

        assertThrows(IllegalArgumentException.class, () -> guestService.updateGuest(null));
        Guest invalidId = new Guest("First", "Last", "0101", "a@b.com", "NID");
        invalidId.setGuestId(0);
        assertThrows(IllegalArgumentException.class, () -> guestService.updateGuest(invalidId));
        Guest ghost = new Guest("First", "Last", "0101", "a@b.com", "NID");
        ghost.setGuestId(999);
        assertThrows(IllegalArgumentException.class, () -> guestService.updateGuest(ghost));

        Guest invalidName = new Guest("", "  ", "0101", "a@b.com", "NID");
        invalidName.setGuestId(1);
        assertThrows(IllegalArgumentException.class, () -> guestService.updateGuest(invalidName));

        assertThrows(IllegalArgumentException.class, () -> guestService.deleteGuest(0));
        assertThrows(IllegalArgumentException.class, () -> guestService.deleteGuest(-1));
        assertThrows(IllegalArgumentException.class, () -> guestService.deleteGuest(999));
    }

    @Test
    @DisplayName("deleteGuest: rejects deletion when Guest has any BookingGuest history")
    void testDeleteGuest_RejectsWhenBookingHistoryExists() {
        Guest guest = new Guest("Bob", "Brown", "01088888888", "bob@example.com", "NID2002");
        guestService.createGuest(guest);
        int guestId = guest.getGuestId();

        fakeGuestDAO.hasBookingHistory = true; // Guest has booking records

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> guestService.deleteGuest(guestId));
        assertTrue(ex.getMessage().contains("associated booking history"));
        assertNotNull(fakeGuestDAO.findById(guestId), "Guest entity must not be deleted from DAO");
    }

    @Test
    @DisplayName("deleteGuest: succeeds when Guest has no booking history")
    void testDeleteGuest_SucceedsWhenNoBookingHistory() {
        Guest guest = new Guest("Charlie", "Chaplin", "01077777777", "charlie@example.com", "NID3003");
        guestService.createGuest(guest);
        int guestId = guest.getGuestId();

        fakeGuestDAO.hasBookingHistory = false; // No booking history

        guestService.deleteGuest(guestId);
        assertNull(fakeGuestDAO.findById(guestId));
    }

    @Test
    @DisplayName("deleteGuest: throws IllegalStateException when guest has historical Stay records")
    void testDeleteGuest_RejectsWhenStaysExist() {
        Guest guest = new Guest("Alice", "Stay", "01088888888", "alice@stay.com", "NIDSTAY1");
        guestService.createGuest(guest);
        int guestId = guest.getGuestId();

        fakeGuestDAO.hasBookingHistory = false;
        Booking booking = new Booking();
        booking.setBookingId(401);
        com.hotel.model.Room room = new com.hotel.model.Room("R401", 2, java.math.BigDecimal.valueOf(100), com.hotel.model.enums.RoomStatus.AVAILABLE);
        room.setRoomId(401);
        fakeStayDAO.save(new com.hotel.model.Stay(booking, room, guest, java.time.LocalDateTime.now()));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> guestService.deleteGuest(guestId));
        assertTrue(ex.getMessage().contains("stay history"));
        assertNotNull(fakeGuestDAO.findById(guestId), "Guest with stay history must not be deleted");
    }

    // ================= Test Doubles =================

    private static class FakeGuestDAO implements IGuestDAO {
        private final Map<Integer, Guest> db = new HashMap<>();
        private int sequence = 1;
        boolean hasBookingHistory = false;

        @Override
        public void save(Guest entity) {
            if (entity.getGuestId() <= 0) {
                entity.setGuestId(sequence++);
            }
            db.put(entity.getGuestId(), entity);
        }

        @Override
        public Guest findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Guest> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Guest update(Guest entity) {
            db.put(entity.getGuestId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }

        @Override
        public Guest findByNationalId(String nationalId) {
            if (nationalId == null) return null;
            return db.values().stream()
                    .filter(g -> g.getNationalId() != null && g.getNationalId().equals(nationalId.trim()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public Guest findByEmail(String email) {
            if (email == null) return null;
            return db.values().stream()
                    .filter(g -> g.getEmail() != null && g.getEmail().equalsIgnoreCase(email.trim()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public Guest findByPhone(String phone) {
            if (phone == null) return null;
            return db.values().stream()
                    .filter(g -> g.getPhone() != null && g.getPhone().equals(phone.trim()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public boolean hasBookingHistory(int guestId) {
            return hasBookingHistory;
        }

        @Override
        public boolean existsByNationalId(String nationalId, int excludeGuestId) {
            if (nationalId == null) return false;
            return db.values().stream()
                    .anyMatch(g -> g.getGuestId() != excludeGuestId
                            && g.getNationalId() != null && g.getNationalId().equals(nationalId.trim()));
        }

        @Override
        public boolean existsByEmail(String email, int excludeGuestId) {
            if (email == null) return false;
            return db.values().stream()
                    .anyMatch(g -> g.getGuestId() != excludeGuestId
                            && g.getEmail() != null && g.getEmail().equalsIgnoreCase(email.trim()));
        }

        @Override
        public boolean existsByPhone(String phone, int excludeGuestId) {
            if (phone == null) return false;
            return db.values().stream()
                    .anyMatch(g -> g.getGuestId() != excludeGuestId
                            && g.getPhone() != null && g.getPhone().equals(phone.trim()));
        }
    }
}

