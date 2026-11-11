package com.hotel.integration;

import com.hotel.model.*;
import com.hotel.model.Package;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for BookingService against SQL Server (HotelDB).
 * Tests all 17 public methods with real database persistence, cascading associations,
 * authoritative price snapshots, room availability validation, and transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class BookingServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Hotel sharedHotel;
    private static RoomType sharedRoomType;
    private static Room roomA;
    private static Room roomB;
    private static Package testPackage;
    private static Service testService;
    private static Guest primaryGuest;
    private static Guest secondaryGuest;

    private static Booking sharedBooking;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();

        // 1. Create Hotel in HotelDB
        sharedHotel = new Hotel(IntegrationTestHelper.unique("BKSvcHotel"), "Cairo Nile Corniche");
        helper.hotelService.createHotel(sharedHotel);
        helper.trackHotel(sharedHotel.getHotelId());

        // 2. Create RoomType in HotelDB
        sharedRoomType = new RoomType(IntegrationTestHelper.unique("BKSvcType"), "Luxury Type", 4, new BigDecimal("250.00"));
        helper.roomTypeService.createRoomType(sharedRoomType);
        helper.trackRoomType(sharedRoomType.getRoomTypeId());

        // 3. Create 2 Rooms in HotelDB
        roomA = new Room(IntegrationTestHelper.unique("R-A"), 2, new BigDecimal("250.00"), RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);
        helper.roomService.createRoom(roomA);
        helper.trackRoom(roomA.getRoomId());

        roomB = new Room(IntegrationTestHelper.unique("R-B"), 3, new BigDecimal("350.00"), RoomStatus.AVAILABLE, sharedHotel, sharedRoomType);
        helper.roomService.createRoom(roomB);
        helper.trackRoom(roomB.getRoomId());

        // 4. Create Package in HotelDB
        testPackage = new Package(IntegrationTestHelper.unique("Pkg-Spa"), "All-day Spa Access", new BigDecimal("120.00"));
        helper.packageService.createPackage(testPackage);
        helper.trackPackage(testPackage.getPackageId());

        // 5. Create Service in HotelDB
        testService = new Service(IntegrationTestHelper.unique("Srv-Airport"), "Airport Pickup & Dropoff", new BigDecimal("60.00"));
        helper.serviceService.createService(testService);
        helper.trackService(testService.getServiceId());

        // 6. Create 2 Guests in HotelDB
        String nat1 = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String email1 = IntegrationTestHelper.unique("g1") + "@guest.com";
        String phone1 = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));
        primaryGuest = new Guest("Michael", "Corleone", phone1, email1, nat1,
                LocalDate.of(1980, 1, 1), "Italian", "Sicily");
        helper.guestService.createGuest(primaryGuest);
        helper.trackGuest(primaryGuest.getGuestId());

        String nat2 = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String email2 = IntegrationTestHelper.unique("g2") + "@guest.com";
        String phone2 = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));
        secondaryGuest = new Guest("Kay", "Adams", phone2, email2, nat2,
                LocalDate.of(1982, 3, 15), "American", "New York");
        helper.guestService.createGuest(secondaryGuest);
        helper.trackGuest(secondaryGuest.getGuestId());
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createBooking
    @Test
    @Order(1)
    @DisplayName("createBooking: persists Booking with authoritative price snapshots and associations in HotelDB")
    void testCreateBooking_Success() {
        Booking booking = new Booking();
        String ref = IntegrationTestHelper.unique("BK-INT");
        booking.setBookingReference(ref);
        LocalDate checkIn = LocalDate.now().plusDays(40);
        LocalDate checkOut = LocalDate.now().plusDays(45); // 5 nights
        booking.setCheckInDate(checkIn);
        booking.setCheckOutDate(checkOut);
        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setNumberOfGuests(1);

        helper.bookingService.addRoom(booking, roomA);
        helper.bookingService.addGuest(booking, primaryGuest, "Primary VIP");

        helper.bookingService.createBooking(booking);
        assertTrue(booking.getBookingId() > 0, "Persisted booking must receive auto-generated ID from HotelDB");
        helper.trackBooking(booking.getBookingId());
        sharedBooking = booking;

        // Verify total amount = 5 nights * 250.00 = 1250.00
        BigDecimal expectedTotal = new BigDecimal("1250.00");
        assertEquals(0, expectedTotal.compareTo(booking.getTotalAmount()));

        // Verify in DB via BookingDAO
        Booking reloaded = helper.bookingDAO.findById(booking.getBookingId());
        assertNotNull(reloaded, "Booking must exist in HotelDB");
        assertEquals(ref, reloaded.getBookingReference());
        assertEquals(BookingStatus.PENDING, reloaded.getBookingStatus());
        assertEquals(0, expectedTotal.compareTo(reloaded.getTotalAmount()));
        assertEquals(1, reloaded.getNumberOfGuests());
        assertNotNull(reloaded.getBookingRooms());
        assertEquals(1, reloaded.getBookingRooms().size());
        assertNotNull(reloaded.getBookingGuests());
        assertEquals(1, reloaded.getBookingGuests().size());
    }

    @Test
    @Order(2)
    @DisplayName("createBooking: validates nulls, dates, guest counts, room availability and overlap in HotelDB")
    void testCreateBooking_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.createBooking(null));

        // Missing reference
        Booking noRef = new Booking();
        noRef.setCheckInDate(LocalDate.now().plusDays(5));
        noRef.setCheckOutDate(LocalDate.now().plusDays(10));
        noRef.setNumberOfGuests(1);
        helper.bookingService.addRoom(noRef, roomB);
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.createBooking(noRef));

        // CheckIn after CheckOut
        Booking invalidDates = new Booking();
        invalidDates.setBookingReference(IntegrationTestHelper.unique("BK-INV"));
        invalidDates.setCheckInDate(LocalDate.now().plusDays(10));
        invalidDates.setCheckOutDate(LocalDate.now().plusDays(5));
        invalidDates.setNumberOfGuests(1);
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.createBooking(invalidDates));

        // Past check-in
        Booking pastCheckIn = new Booking();
        pastCheckIn.setBookingReference(IntegrationTestHelper.unique("BK-PAST"));
        pastCheckIn.setCheckInDate(LocalDate.now().minusDays(5));
        pastCheckIn.setCheckOutDate(LocalDate.now().plusDays(2));
        pastCheckIn.setNumberOfGuests(1);
        helper.bookingService.addRoom(pastCheckIn, roomB);
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.createBooking(pastCheckIn));

        // Zero numberOfGuests (M-9 Condition 1)
        Booking zeroGuests = new Booking();
        zeroGuests.setBookingReference(IntegrationTestHelper.unique("BK-ZERO"));
        zeroGuests.setCheckInDate(LocalDate.now().plusDays(50));
        zeroGuests.setCheckOutDate(LocalDate.now().plusDays(55));
        zeroGuests.setNumberOfGuests(0);
        helper.bookingService.addRoom(zeroGuests, roomB);
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.createBooking(zeroGuests));

        // Overlapping booking with Room A in real DB (tested via addRoom)
        Booking overlapping = new Booking();
        overlapping.setBookingReference(IntegrationTestHelper.unique("BK-OVER"));
        overlapping.setCheckInDate(sharedBooking.getCheckInDate().plusDays(1)); // Overlaps sharedBooking
        overlapping.setCheckOutDate(sharedBooking.getCheckOutDate().minusDays(1));
        overlapping.setNumberOfGuests(1);
        overlapping.setBookingStatus(BookingStatus.PENDING);

        IllegalStateException overlapEx = assertThrows(IllegalStateException.class,
                () -> helper.bookingService.addRoom(overlapping, roomA));
        assertTrue(overlapEx.getMessage().contains("not available during this period"));

        // Overlapping booking with Room A in real DB (tested via createBooking)
        Booking directOverlap = new Booking();
        directOverlap.setBookingReference(IntegrationTestHelper.unique("BK-OVER2"));
        directOverlap.setCheckInDate(sharedBooking.getCheckInDate().plusDays(1));
        directOverlap.setCheckOutDate(sharedBooking.getCheckOutDate().minusDays(1));
        directOverlap.setNumberOfGuests(1);
        directOverlap.setBookingStatus(BookingStatus.PENDING);
        directOverlap.getBookingRooms().add(new BookingRoom(directOverlap, roomA, roomA.getPrice()));

        IllegalStateException createOverlapEx = assertThrows(IllegalStateException.class,
                () -> helper.bookingService.createBooking(directOverlap));
        assertTrue(createOverlapEx.getMessage().contains("already booked during this period"));
    }

    // 2. getBookingById, getAllBookings
    @Test
    @Order(3)
    @DisplayName("getBooking lookups: retrieves booking by ID and list of all bookings from HotelDB")
    void testBookingLookups() {
        Booking found = helper.bookingService.getBookingById(sharedBooking.getBookingId());
        assertNotNull(found);
        assertEquals(sharedBooking.getBookingReference(), found.getBookingReference());

        List<Booking> all = helper.bookingService.getAllBookings();
        assertNotNull(all);
        assertFalse(all.isEmpty(), "Bookings list must not be empty in HotelDB");

        assertNull(helper.bookingService.getBookingById(999999));
        assertNull(helper.bookingService.getBookingById(0));
    }

    // 3. addRoom, removeRoom
    @Test
    @Order(4)
    @DisplayName("addRoom & removeRoom: adds Room B to booking in HotelDB, recalculates price, and removes it")
    void testAddAndRemoveRoom() {
        // Use a dedicated booking for testing room addition and removal to keep sharedBooking isolated
        Booking roomTestBooking = new Booking();
        roomTestBooking.setBookingReference(IntegrationTestHelper.unique("BK-ROOM-TEST"));
        roomTestBooking.setCheckInDate(LocalDate.now().plusDays(60));
        roomTestBooking.setCheckOutDate(LocalDate.now().plusDays(65)); // 5 nights
        roomTestBooking.setBookingStatus(BookingStatus.PENDING);
        roomTestBooking.setNumberOfGuests(1);

        helper.bookingService.addRoom(roomTestBooking, roomA);
        helper.bookingService.createBooking(roomTestBooking);
        helper.trackBooking(roomTestBooking.getBookingId());

        // Re-fetch from DB to ensure persisted child entity IDs
        Booking reloadedBooking = helper.bookingDAO.findById(roomTestBooking.getBookingId());
        reloadedBooking.setNumberOfGuests(3);

        // Add Room B to reloadedBooking
        helper.bookingService.addRoom(reloadedBooking, roomB);
        assertEquals(2, reloadedBooking.getBookingRooms().size());

        // Verify total price updated: 5 nights * (250 + 350) = 3000.00
        BigDecimal expectedTotal = new BigDecimal("3000.00");
        assertEquals(0, expectedTotal.compareTo(reloadedBooking.getTotalAmount()));

        // Verify in DB via DAO
        Booking reloadedWithRoomB = helper.bookingDAO.findById(reloadedBooking.getBookingId());
        assertEquals(2, reloadedWithRoomB.getBookingRooms().size());
        assertEquals(0, expectedTotal.compareTo(reloadedWithRoomB.getTotalAmount()));

        // Adding duplicate room B throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> helper.bookingService.addRoom(reloadedWithRoomB, roomB));

        // Remove Room B
        reloadedWithRoomB.setNumberOfGuests(1); // reduce guest count before removing room
        helper.bookingService.removeRoom(reloadedWithRoomB, roomB.getRoomId());
        assertEquals(1, reloadedWithRoomB.getBookingRooms().size());

        // Total should return to 5 * 250 = 1250.00
        BigDecimal restoredTotal = new BigDecimal("1250.00");
        assertEquals(0, restoredTotal.compareTo(reloadedWithRoomB.getTotalAmount()));

        // Removing non-existent room throws IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.removeRoom(reloadedWithRoomB, 999999));
    }

    // 4. addPackage, removePackage
    @Test
    @Order(5)
    @DisplayName("addPackage & removePackage: attaches package with snapshot catalog price and removes from HotelDB")
    void testAddAndRemovePackage() {
        Booking pkgBooking = new Booking();
        pkgBooking.setBookingReference(IntegrationTestHelper.unique("BK-PKG-TEST"));
        pkgBooking.setCheckInDate(LocalDate.now().plusDays(70));
        pkgBooking.setCheckOutDate(LocalDate.now().plusDays(75)); // 5 nights * 250 = 1250
        pkgBooking.setBookingStatus(BookingStatus.PENDING);
        pkgBooking.setNumberOfGuests(1);

        helper.bookingService.addRoom(pkgBooking, roomA);
        helper.bookingService.createBooking(pkgBooking);
        helper.trackBooking(pkgBooking.getBookingId());

        Booking reloadedPkg = helper.bookingDAO.findById(pkgBooking.getBookingId());
        helper.bookingService.addPackage(reloadedPkg, testPackage);
        assertEquals(1, reloadedPkg.getBookingPackages().size());

        // Total updated: 1250.00 + 120.00 = 1370.00
        BigDecimal expectedTotal = new BigDecimal("1370.00");
        assertEquals(0, expectedTotal.compareTo(reloadedPkg.getTotalAmount()));

        // Verify in DB
        Booking inDb = helper.bookingDAO.findById(reloadedPkg.getBookingId());
        assertEquals(1, inDb.getBookingPackages().size());
        assertEquals(0, expectedTotal.compareTo(inDb.getTotalAmount()));

        // Adding duplicate package throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> helper.bookingService.addPackage(inDb, testPackage));

        // Remove Package
        helper.bookingService.removePackage(inDb, testPackage.getPackageId());
        assertEquals(0, inDb.getBookingPackages().size());

        // Total restored: 1250.00
        assertEquals(0, new BigDecimal("1250.00").compareTo(inDb.getTotalAmount()));

        // Removing non-existent package throws IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.removePackage(inDb, 999999));
    }

    // 5. addService (both overloads), updateServiceQuantity, removeService
    @Test
    @Order(6)
    @DisplayName("addService, updateServiceQuantity & removeService: manages service orders with date validation and snapshots in HotelDB")
    void testServiceOperations() {
        Booking srvBooking = new Booking();
        srvBooking.setBookingReference(IntegrationTestHelper.unique("BK-SRV-TEST"));
        srvBooking.setCheckInDate(LocalDate.now().plusDays(80));
        srvBooking.setCheckOutDate(LocalDate.now().plusDays(85)); // 5 nights * 250 = 1250
        srvBooking.setBookingStatus(BookingStatus.PENDING);
        srvBooking.setNumberOfGuests(1);

        helper.bookingService.addRoom(srvBooking, roomA);
        helper.bookingService.createBooking(srvBooking);
        helper.trackBooking(srvBooking.getBookingId());

        Booking reloadedSrv = helper.bookingDAO.findById(srvBooking.getBookingId());

        // 1. Add service without date (defaults to checkInDate)
        helper.bookingService.addService(reloadedSrv, testService, 2);
        assertEquals(1, reloadedSrv.getBookingServices().size());

        // Total updated: 1250.00 + (2 * 60.00) = 1370.00
        BigDecimal totalWithService = new BigDecimal("1370.00");
        assertEquals(0, totalWithService.compareTo(reloadedSrv.getTotalAmount()));

        // 2. Add repeated service on specific date within stay (M-3)
        LocalDate serviceDate = reloadedSrv.getCheckInDate().plusDays(2);
        helper.bookingService.addService(reloadedSrv, testService, 1, serviceDate);
        assertEquals(2, reloadedSrv.getBookingServices().size());

        // Total updated: 1370.00 + 60.00 = 1430.00
        BigDecimal totalWith2Services = new BigDecimal("1430.00");
        assertEquals(0, totalWith2Services.compareTo(reloadedSrv.getTotalAmount()));

        // Service date out of bounds throws IllegalArgumentException
        LocalDate beforeCheckIn = reloadedSrv.getCheckInDate().minusDays(1);
        assertThrows(IllegalArgumentException.class,
                () -> helper.bookingService.addService(reloadedSrv, testService, 1, beforeCheckIn));

        LocalDate onCheckOut = reloadedSrv.getCheckOutDate();
        assertThrows(IllegalArgumentException.class,
                () -> helper.bookingService.addService(reloadedSrv, testService, 1, onCheckOut));

        // 3. Update service quantity
        int firstBookingServiceId = reloadedSrv.getBookingServices().get(0).getBookingServiceId();
        int secondBookingServiceId = reloadedSrv.getBookingServices().get(1).getBookingServiceId();
        helper.bookingService.updateServiceQuantity(reloadedSrv, firstBookingServiceId, 4);
        assertEquals(0, new BigDecimal("1550.00").compareTo(reloadedSrv.getTotalAmount()));

        // Update quantity to <= 0 throws IllegalArgumentException
        assertThrows(IllegalArgumentException.class,
                () -> helper.bookingService.updateServiceQuantity(reloadedSrv, firstBookingServiceId, 0));

        // 4. Remove service
        helper.bookingService.removeService(reloadedSrv, firstBookingServiceId);
        helper.bookingService.removeService(reloadedSrv, secondBookingServiceId);
        assertEquals(0, reloadedSrv.getBookingServices().size());
        assertEquals(0, new BigDecimal("1250.00").compareTo(reloadedSrv.getTotalAmount()));

        // Remove non-existent service throws IllegalArgumentException
        assertThrows(IllegalArgumentException.class,
                () -> helper.bookingService.removeService(reloadedSrv, 999999));
    }

    // 6. addGuest, updateGuestRole
    @Test
    @Order(7)
    @DisplayName("addGuest & updateGuestRole: enforces capacity and updates guest role in HotelDB")
    void testGuestOperations() {
        // Sync sharedBooking from DB
        sharedBooking = helper.bookingDAO.findById(sharedBooking.getBookingId());

        // Room A capacity is 2. Currently numberOfGuests is 1, so adding a 2nd guest without increasing numberOfGuests throws
        IllegalStateException countEx = assertThrows(IllegalStateException.class,
                () -> helper.bookingService.addGuest(sharedBooking, secondaryGuest));
        assertTrue(countEx.getMessage().contains("exceeds declared numberOfGuests"));

        // Increase numberOfGuests to 2 (within room A capacity of 2)
        sharedBooking.setNumberOfGuests(2);
        helper.bookingService.addGuest(sharedBooking, secondaryGuest, "Accompanying Guest");
        assertEquals(2, sharedBooking.getBookingGuests().size());

        // Reload so sharedBooking child associations have persisted database IDs
        sharedBooking = helper.bookingDAO.findById(sharedBooking.getBookingId());
        assertEquals(2, sharedBooking.getBookingGuests().size());

        // Duplicate guest throws IllegalStateException
        assertThrows(IllegalStateException.class,
                () -> helper.bookingService.addGuest(sharedBooking, secondaryGuest));

        // Create and persist third guest in HotelDB to test exceeding room capacity
        String nat3 = "NAT" + String.format(Locale.US, "%010d", (int) (Math.random() * 1000000000));
        String email3 = IntegrationTestHelper.unique("sonny") + "@guest.com";
        String phone3 = "011" + String.format(Locale.US, "%08d", (int) (Math.random() * 100000000));
        Guest thirdGuest = new Guest("Sonny", "Corleone", phone3, email3, nat3,
                LocalDate.of(1975, 4, 10), "Italian", "Sicily");
        helper.guestService.createGuest(thirdGuest);
        helper.trackGuest(thirdGuest.getGuestId());

        sharedBooking.setNumberOfGuests(3); // Declare 3, but room A only holds 2
        IllegalStateException capEx = assertThrows(IllegalStateException.class,
                () -> helper.bookingService.addGuest(sharedBooking, thirdGuest));
        assertTrue(capEx.getMessage().contains("exceeds authoritative room capacity"));
        sharedBooking.setNumberOfGuests(2); // restore

        // Update guest role in real DB
        helper.bookingService.updateGuestRole(sharedBooking, secondaryGuest.getGuestId(), "Co-Head of Family");
        Booking reloadedRole = helper.bookingDAO.findById(sharedBooking.getBookingId());
        BookingGuest bg = reloadedRole.getBookingGuests().stream()
                .filter(g -> g.getGuest().getGuestId() == secondaryGuest.getGuestId())
                .findFirst().orElse(null);
        assertNotNull(bg);
        assertEquals("Co-Head of Family", bg.getGuestRole());

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.updateGuestRole(sharedBooking, 0, "Role"));
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.updateGuestRole(sharedBooking, secondaryGuest.getGuestId(), ""));
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.updateGuestRole(sharedBooking, 999999, "Role"));
    }

    // 7. confirm, hasConflicts, calculateTotal
    @Test
    @Order(8)
    @DisplayName("confirm, hasConflicts & calculateTotal: validates state transitions and conflict detection in HotelDB")
    void testConfirmAndConflicts() {
        sharedBooking = helper.bookingDAO.findById(sharedBooking.getBookingId());

        // hasConflicts on non-conflicting booking
        assertFalse(helper.bookingService.hasConflicts(sharedBooking));

        // Confirm booking
        helper.bookingService.confirm(sharedBooking);
        assertEquals(BookingStatus.CONFIRMED, sharedBooking.getBookingStatus());

        // Verify in DB
        Booking reloaded = helper.bookingDAO.findById(sharedBooking.getBookingId());
        assertEquals(BookingStatus.CONFIRMED, reloaded.getBookingStatus());

        // Confirming non-pending booking throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> helper.bookingService.confirm(sharedBooking));

        // calculateTotal
        BigDecimal calculated = helper.bookingService.calculateTotal(sharedBooking);
        assertEquals(0, new BigDecimal("1250.00").compareTo(calculated));
    }

    // 8. updateBooking
    @Test
    @Order(9)
    @DisplayName("updateBooking: updates booking reference and persisted state in HotelDB")
    void testUpdateBooking() {
        sharedBooking = helper.bookingDAO.findById(sharedBooking.getBookingId());

        String newRef = IntegrationTestHelper.unique("BK-UPD");
        sharedBooking.setBookingReference(newRef);

        Booking updated = helper.bookingService.updateBooking(sharedBooking);
        assertNotNull(updated);
        assertEquals(newRef, updated.getBookingReference());

        // Verify in DB
        Booking reloaded = helper.bookingDAO.findById(sharedBooking.getBookingId());
        assertEquals(newRef, reloaded.getBookingReference());

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.updateBooking(null));
        Booking unpersisted = new Booking();
        unpersisted.setBookingId(0);
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.updateBooking(unpersisted));
    }

    // 9. cancel
    @Test
    @Order(10)
    @DisplayName("cancel: cancels booking in HotelDB and returns cancelled amount")
    void testCancelBooking() {
        sharedBooking = helper.bookingDAO.findById(sharedBooking.getBookingId());

        BigDecimal cancelledAmount = helper.bookingService.cancel(sharedBooking);
        assertEquals(0, new BigDecimal("1250.00").compareTo(cancelledAmount));
        assertEquals(BookingStatus.CANCELLED, sharedBooking.getBookingStatus());

        // Verify in DB
        Booking reloaded = helper.bookingDAO.findById(sharedBooking.getBookingId());
        assertEquals(BookingStatus.CANCELLED, reloaded.getBookingStatus());

        // Cancelling already cancelled booking throws IllegalStateException
        assertThrows(IllegalStateException.class, () -> helper.bookingService.cancel(sharedBooking));
    }

    // 10. deleteBooking
    @Test
    @Order(11)
    @DisplayName("deleteBooking: cascades deletion of junction records and removes booking from HotelDB")
    void testDeleteBooking() {
        int bookingId = sharedBooking.getBookingId();
        helper.bookingService.deleteBooking(bookingId);

        // Verify booking is deleted from HotelDB
        assertNull(helper.bookingDAO.findById(bookingId), "Booking must be deleted from HotelDB");

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.deleteBooking(0));
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.deleteBooking(-1));
        assertThrows(IllegalArgumentException.class, () -> helper.bookingService.deleteBooking(999999));
    }
}
