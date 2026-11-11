package com.hotel.integration;

import com.hotel.model.*;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for GuestService against SQL Server (HotelDB).
 * Tests all 8 public methods with real database persistence, uniqueness constraints,
 * and booking history safety checks.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class GuestServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Guest sharedGuest;
    private static Guest secondaryGuest;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createGuest
    @Test
    @Order(1)
    @DisplayName("createGuest: persists guest in HotelDB with trimmed fields and auto-generated ID")
    void testCreateGuest_Success() {
        String natId = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String email = IntegrationTestHelper.unique("guest") + "@traveler.com";
        String phone = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));

        Guest guest = new Guest("  John  ", "  Doe  ", phone, "  " + email + "  ", natId,
                LocalDate.of(1990, 5, 20), "  Egyptian  ", "  123 Nile St, Cairo  ");

        helper.guestService.createGuest(guest);
        assertTrue(guest.getGuestId() > 0, "Persisted guest must receive auto-generated ID from HotelDB");
        helper.trackGuest(guest.getGuestId());
        sharedGuest = guest;

        // Verify in DB via DAO
        Guest reloaded = helper.guestDAO.findById(guest.getGuestId());
        assertNotNull(reloaded, "Guest must exist in HotelDB");
        assertEquals("John", reloaded.getFirstName());
        assertEquals("Doe", reloaded.getLastName());
        assertEquals(natId, reloaded.getNationalId());
        assertEquals(email, reloaded.getEmail());
        assertEquals(phone, reloaded.getPhone());
        assertEquals(LocalDate.of(1990, 5, 20), reloaded.getDateOfBirth());
        assertEquals("Egyptian", reloaded.getNationality());
        assertEquals("123 Nile St, Cairo", reloaded.getAddress());
    }

    @Test
    @Order(2)
    @DisplayName("createGuest: validates nulls, blank names, and duplicate unique constraints in HotelDB")
    void testCreateGuest_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.createGuest(null));

        // Missing both first and last name
        Guest nameless = new Guest("", "   ", "01111111111", "a@b.com", "NAT123", null, null, null);
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.createGuest(nameless));

        // Duplicate national ID in real DB
        Guest dupNatId = new Guest("Jane", "Doe", "01199990001", "unique1@b.com", sharedGuest.getNationalId(), null, null, null);
        IllegalStateException exNat = assertThrows(IllegalStateException.class,
                () -> helper.guestService.createGuest(dupNatId));
        assertTrue(exNat.getMessage().contains("already exists"));

        // Duplicate email in real DB
        Guest dupEmail = new Guest("Jane", "Doe", "01199990002", sharedGuest.getEmail(), "NAT9999999999", null, null, null);
        IllegalStateException exEmail = assertThrows(IllegalStateException.class,
                () -> helper.guestService.createGuest(dupEmail));
        assertTrue(exEmail.getMessage().contains("already exists"));

        // Duplicate phone in real DB
        Guest dupPhone = new Guest("Jane", "Doe", sharedGuest.getPhone(), "unique2@b.com", "NAT8888888888", null, null, null);
        IllegalStateException exPhone = assertThrows(IllegalStateException.class,
                () -> helper.guestService.createGuest(dupPhone));
        assertTrue(exPhone.getMessage().contains("already exists"));
    }

    // 2. Secondary Guest for collision / list testing
    @Test
    @Order(3)
    @DisplayName("createGuest: persists secondary guest for isolation and collision testing")
    void testCreateSecondaryGuest() {
        String natId = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String email = IntegrationTestHelper.unique("sec_guest") + "@traveler.com";
        String phone = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));

        Guest guest = new Guest("Sarah", "Connor", phone, email, natId,
                LocalDate.of(1985, 3, 10), "American", "Los Angeles");
        helper.guestService.createGuest(guest);
        assertTrue(guest.getGuestId() > 0);
        helper.trackGuest(guest.getGuestId());
        secondaryGuest = guest;
    }

    // 3. Lookups: getGuestById, getGuestByNationalId, getGuestByEmail, getGuestByPhone, getAllGuests
    @Test
    @Order(4)
    @DisplayName("Guest lookups: retrieves guest by ID, national ID, email, phone, and all guests from HotelDB")
    void testGuestLookups() {
        // By ID
        Guest foundById = helper.guestService.getGuestById(sharedGuest.getGuestId());
        assertNotNull(foundById);
        assertEquals(sharedGuest.getFirstName(), foundById.getFirstName());

        // By National ID
        Guest foundByNat = helper.guestService.getGuestByNationalId(sharedGuest.getNationalId());
        assertNotNull(foundByNat);
        assertEquals(sharedGuest.getGuestId(), foundByNat.getGuestId());

        // By Email
        Guest foundByEmail = helper.guestService.getGuestByEmail(sharedGuest.getEmail());
        assertNotNull(foundByEmail);
        assertEquals(sharedGuest.getGuestId(), foundByEmail.getGuestId());

        // By Phone
        Guest foundByPhone = helper.guestService.getGuestByPhone(sharedGuest.getPhone());
        assertNotNull(foundByPhone);
        assertEquals(sharedGuest.getGuestId(), foundByPhone.getGuestId());

        // All guests
        List<Guest> all = helper.guestService.getAllGuests();
        assertNotNull(all);
        assertTrue(all.size() >= 2, "Must contain at least 2 created test guests");

        // Edge / negative lookups
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.getGuestById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.getGuestById(-1));
        assertNull(helper.guestService.getGuestById(999999));
        assertNull(helper.guestService.getGuestByNationalId(null));
        assertNull(helper.guestService.getGuestByNationalId(""));
        assertNull(helper.guestService.getGuestByNationalId("NON_EXISTENT_NAT_123"));
        assertNull(helper.guestService.getGuestByEmail(null));
        assertNull(helper.guestService.getGuestByEmail(""));
        assertNull(helper.guestService.getGuestByEmail("nonexistent_guest@domain.com"));
        assertNull(helper.guestService.getGuestByPhone(null));
        assertNull(helper.guestService.getGuestByPhone(""));
        assertNull(helper.guestService.getGuestByPhone("00000000000"));
    }

    // 4. updateGuest
    @Test
    @Order(5)
    @DisplayName("updateGuest: updates fields in HotelDB and validates uniqueness")
    void testUpdateGuest() {
        String newNatId = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String newEmail = IntegrationTestHelper.unique("john_upd") + "@traveler.com";
        String newPhone = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));

        sharedGuest.setFirstName("Jonathan");
        sharedGuest.setLastName("Doe-Smith");
        sharedGuest.setNationalId(newNatId);
        sharedGuest.setEmail(newEmail);
        sharedGuest.setPhone(newPhone);
        sharedGuest.setNationality("British");
        sharedGuest.setAddress("456 Oxford St, London");

        Guest updated = helper.guestService.updateGuest(sharedGuest);
        assertNotNull(updated);
        assertEquals("Jonathan", updated.getFirstName());
        assertEquals("Doe-Smith", updated.getLastName());
        assertEquals(newNatId, updated.getNationalId());
        assertEquals(newEmail, updated.getEmail());
        assertEquals(newPhone, updated.getPhone());
        assertEquals("British", updated.getNationality());
        assertEquals("456 Oxford St, London", updated.getAddress());

        // Verify in DB via DAO
        Guest reloaded = helper.guestDAO.findById(sharedGuest.getGuestId());
        assertEquals("Jonathan", reloaded.getFirstName());
        assertEquals(newEmail, reloaded.getEmail());

        // Updating with own data is allowed
        assertDoesNotThrow(() -> helper.guestService.updateGuest(sharedGuest));

        // Colliding with secondaryGuest's email in real DB
        Guest emailCollision = new Guest("Jon", "Doe", "01177776666", secondaryGuest.getEmail(), "NAT7777777777", null, null, null);
        emailCollision.setGuestId(sharedGuest.getGuestId());
        IllegalStateException exEmail = assertThrows(IllegalStateException.class,
                () -> helper.guestService.updateGuest(emailCollision));
        assertTrue(exEmail.getMessage().contains("already exists"));

        // Colliding with secondaryGuest's national ID in real DB
        Guest natCollision = new Guest("Jon", "Doe", "01177776666", "uniq_email@b.com", secondaryGuest.getNationalId(), null, null, null);
        natCollision.setGuestId(sharedGuest.getGuestId());
        IllegalStateException exNat = assertThrows(IllegalStateException.class,
                () -> helper.guestService.updateGuest(natCollision));
        assertTrue(exNat.getMessage().contains("already exists"));

        // Colliding with secondaryGuest's phone in real DB
        Guest phoneCollision = new Guest("Jon", "Doe", secondaryGuest.getPhone(), "uniq_email2@b.com", "NAT6666666666", null, null, null);
        phoneCollision.setGuestId(sharedGuest.getGuestId());
        IllegalStateException exPhone = assertThrows(IllegalStateException.class,
                () -> helper.guestService.updateGuest(phoneCollision));
        assertTrue(exPhone.getMessage().contains("already exists"));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.updateGuest(null));
        Guest invalidId = new Guest("Name", "Last", null, null, null, null, null, null);
        invalidId.setGuestId(0);
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.updateGuest(invalidId));
        Guest nonExistent = new Guest("Name", "Last", null, null, null, null, null, null);
        nonExistent.setGuestId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.updateGuest(nonExistent));
    }

    // 5. deleteGuest
    @Test
    @Order(6)
    @DisplayName("deleteGuest: blocks deletion when guest has booking history; deletes unreferenced guest in HotelDB")
    void testDeleteGuest() {
        // Setup: Create a hotel, room type, room, booking, and link sharedGuest to the booking via BookingGuest
        Hotel hotel = new Hotel(IntegrationTestHelper.unique("GuestHotel"), "Cairo Address");
        helper.hotelService.createHotel(hotel);
        helper.trackHotel(hotel.getHotelId());

        RoomType roomType = new RoomType(IntegrationTestHelper.unique("DeluxeGuest"), "Desc", 2, new BigDecimal("200.00"));
        helper.roomTypeService.createRoomType(roomType);
        helper.trackRoomType(roomType.getRoomTypeId());

        Room room = new Room(IntegrationTestHelper.unique("G101"), 2, new BigDecimal("200.00"), RoomStatus.AVAILABLE, hotel, roomType);
        helper.roomService.createRoom(room);
        helper.trackRoom(room.getRoomId());

        Booking booking = new Booking();
        booking.setBookingReference(IntegrationTestHelper.unique("BK-GUEST"));
        booking.setCheckInDate(LocalDate.now().plusDays(20));
        booking.setCheckOutDate(LocalDate.now().plusDays(25));
        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setNumberOfGuests(1);

        helper.bookingService.addRoom(booking, room);
        helper.bookingService.addGuest(booking, sharedGuest, "Primary Guest");
        helper.bookingService.createBooking(booking);
        helper.trackBooking(booking.getBookingId());

        // Attempt to delete guest with booking history -> must throw IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.guestService.deleteGuest(sharedGuest.getGuestId()));
        assertTrue(ex.getMessage().contains("associated booking history"));

        // Now test deleting secondaryGuest who has NO booking history -> must succeed
        int secGuestId = secondaryGuest.getGuestId();
        helper.guestService.deleteGuest(secGuestId);
        assertNull(helper.guestDAO.findById(secGuestId), "Unreferenced guest must be deleted from HotelDB");

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.deleteGuest(0));
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.deleteGuest(-1));
        assertThrows(IllegalArgumentException.class, () -> helper.guestService.deleteGuest(999999));
    }
}
