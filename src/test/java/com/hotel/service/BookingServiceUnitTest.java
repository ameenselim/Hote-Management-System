package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.model.*;
import com.hotel.model.Package;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceUnitTest {

    private FakeBookingDAO fakeDAO;
    private FakeGenericDAO<Room> fakeRoomDAO;
    private FakeGenericDAO<Package> fakePackageDAO;
    private FakeGenericDAO<Service> fakeServiceDAO;
    private FakePaymentDAO fakePaymentDAO;
    private FakeInvoiceDAO fakeInvoiceDAO;
    private FakeStayDAO fakeStayDAO;
    private BookingService bookingService;
    private Room singleRoom;
    private Room doubleRoom;
    private Room suiteRoom;

    @BeforeEach
    void setUp() {
        fakeDAO = new FakeBookingDAO();
        fakeRoomDAO = new FakeGenericDAO<>();
        fakePackageDAO = new FakeGenericDAO<>();
        fakeServiceDAO = new FakeGenericDAO<>();
        fakeInvoiceDAO = new FakeInvoiceDAO();
        fakePaymentDAO = new FakePaymentDAO(fakeInvoiceDAO);
        fakeStayDAO = new FakeStayDAO(fakeInvoiceDAO);
        bookingService = new BookingService(fakeDAO, fakeRoomDAO, fakePackageDAO, fakeServiceDAO,
                fakePaymentDAO, fakeInvoiceDAO, fakeStayDAO);

        singleRoom = new Room("R101", 1, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        singleRoom.setRoomId(101);
        fakeRoomDAO.save(singleRoom);

        doubleRoom = new Room("R102", 2, BigDecimal.valueOf(200.00), RoomStatus.AVAILABLE);
        doubleRoom.setRoomId(102);
        fakeRoomDAO.save(doubleRoom);

        suiteRoom = new Room("R103", 4, BigDecimal.valueOf(350.00), RoomStatus.AVAILABLE);
        suiteRoom.setRoomId(103);
        fakeRoomDAO.save(suiteRoom);
    }

    private Booking createValidBooking() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-UNIT-001");
        booking.setCheckInDate(LocalDate.now().plusDays(5));
        booking.setCheckOutDate(LocalDate.now().plusDays(8)); // 3 nights
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        BookingRoom br = new BookingRoom(singleRoom, singleRoom.getPrice());
        br.setBooking(booking);
        booking.getBookingRooms().add(br);
        booking.setTotalAmount(bookingService.calculateTotal(booking));

        return booking;
    }

    // =========================================================================
    // 1. Calculation Tests (Pure Business Logic)
    // =========================================================================

    @Test
    @DisplayName("calculateTotal: 1 room, 100/night x 3 nights = 300.00")
    void testCalculateTotalRoomsOnly() {
        Booking booking = createValidBooking();
        BigDecimal total = bookingService.calculateTotal(booking);
        assertEquals(new BigDecimal("300.00"), total);
    }

    @Test
    @DisplayName("calculateTotal: Room (300) + Package (50) + Service (2 x 15 = 30) = 380.00")
    void testCalculateTotalWithPackageAndService() {
        Booking booking = createValidBooking();

        Package pkg = new Package("Breakfast", "Daily breakfast", BigDecimal.valueOf(50.00));
        BookingPackage bp = new BookingPackage(booking, pkg, BigDecimal.valueOf(50.00));
        booking.getBookingPackages().add(bp);

        Service srv = new Service("Laundry", "Shirt washing", BigDecimal.valueOf(15.00));
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                booking, srv, 2, BigDecimal.valueOf(15.00), LocalDate.now().plusDays(6));
        booking.getBookingServices().add(bs);

        BigDecimal total = bookingService.calculateTotal(booking);
        assertEquals(new BigDecimal("380.00"), total);
    }

    // =========================================================================
    // 2. Validation Tests
    // =========================================================================

    @Test
    @DisplayName("Validation: check-in date in the past throws IllegalArgumentException")
    void testValidationPastCheckInThrows() {
        Booking booking = createValidBooking();
        booking.setCheckInDate(LocalDate.now().minusDays(1));

        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(booking));
    }

    @Test
    @DisplayName("Validation: check-out date before check-in date throws IllegalArgumentException")
    void testValidationCheckOutBeforeCheckIn() {
        Booking booking = createValidBooking();
        booking.setCheckOutDate(booking.getCheckInDate().minusDays(1));

        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(booking));
    }

    @Test
    @DisplayName("Validation: number of guests exceeds total room capacity throws IllegalArgumentException")
    void testValidationGuestsExceedCapacity() {
        Booking booking = createValidBooking(); // singleRoom capacity = 1
        booking.setNumberOfGuests(5);

        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(booking));
    }

    @Test
    @DisplayName("Validation: duplicate rooms in the same booking throws IllegalArgumentException")
    void testValidationDuplicateRoomsInBooking() {
        Booking booking = createValidBooking();
        // Add singleRoom again
        BookingRoom br2 = new BookingRoom(singleRoom, singleRoom.getPrice());
        booking.getBookingRooms().add(br2);

        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(booking));
    }

    // =========================================================================
    // 3. State & Modifiability Tests
    // =========================================================================

    @Test
    @DisplayName("Unsaved Booking does not call DAO update when modifying association")
    void testUnsavedBookingDoesNotCallDAOUpdate() {
        Booking booking = createValidBooking(); // bookingId = 0 (not saved)

        Guest guest = new Guest();
        guest.setId(1);
        bookingService.addGuest(booking, guest, "GUEST");

        assertEquals(0, fakeDAO.updateCallCount, "DAO update should NOT be called for unsaved booking");
    }

    @Test
    @DisplayName("Cancelled Booking cannot be modified")
    void testCancelledBookingCannotBeModified() {
        Booking booking = createValidBooking();
        booking.setBookingStatus(BookingStatus.CANCELLED);

        Guest guest = new Guest();
        guest.setId(1);

        assertThrows(IllegalStateException.class, () -> bookingService.addGuest(booking, guest, "GUEST"));
        assertThrows(IllegalStateException.class, () -> bookingService.updateBooking(booking));
    }

    @Test
    @DisplayName("Service: zero or negative quantity throws IllegalArgumentException")
    void testServiceZeroOrNegativeQuantityThrows() {
        Booking booking = createValidBooking();
        Service srv = new Service("Spa", "Massage", BigDecimal.valueOf(50.00));
        srv.setServiceId(1);
        fakeServiceDAO.save(srv);

        assertThrows(IllegalArgumentException.class, () -> bookingService.addService(booking, srv, 0));
        assertThrows(IllegalArgumentException.class, () -> bookingService.addService(booking, srv, -1));
    }

    // =========================================================================
    // 4. BookingRoom Entity Tests
    // =========================================================================

    @Test
    @DisplayName("BookingRoom: calculateRoomCost single night")
    void testBookingRoomCostCalculationSingleNight() {
        Booking booking = new Booking();
        booking.setCheckInDate(LocalDate.now().plusDays(10));
        booking.setCheckOutDate(LocalDate.now().plusDays(11)); // 1 night

        BookingRoom br = new BookingRoom(booking, singleRoom, BigDecimal.valueOf(100.00));
        BigDecimal cost = br.calculateRoomCost();

        assertEquals(new BigDecimal("100.00"), cost);
    }

    @Test
    @DisplayName("BookingRoom: calculateRoomCost multiple nights with rate rounding")
    void testBookingRoomCostMultipleNights() {
        Booking booking = new Booking();
        booking.setCheckInDate(LocalDate.now().plusDays(10));
        booking.setCheckOutDate(LocalDate.now().plusDays(15)); // 5 nights

        BookingRoom br = new BookingRoom(booking, doubleRoom, BigDecimal.valueOf(199.99));
        BigDecimal cost = br.calculateRoomCost();

        assertEquals(new BigDecimal("999.95"), cost);
    }

    @Test
    @DisplayName("BookingRoom: calculateRoomCost throws if booking is missing")
    void testBookingRoomMissingBookingThrows() {
        BookingRoom br = new BookingRoom(singleRoom, BigDecimal.valueOf(100.00));
        assertThrows(IllegalStateException.class, br::calculateRoomCost);
    }

    @Test
    @DisplayName("BookingRoom: calculateRoomCost throws if dates are null")
    void testBookingRoomMissingDatesThrows() {
        Booking booking = new Booking();
        BookingRoom br = new BookingRoom(booking, singleRoom, BigDecimal.valueOf(100.00));
        assertThrows(IllegalStateException.class, br::calculateRoomCost);
    }

    @Test
    @DisplayName("BookingRoom: calculateRoomCost throws if checkOut <= checkIn")
    void testBookingRoomCheckOutBeforeOrEqualToCheckInThrows() {
        Booking booking = new Booking();
        booking.setCheckInDate(LocalDate.now().plusDays(10));
        booking.setCheckOutDate(LocalDate.now().plusDays(10));

        BookingRoom br = new BookingRoom(booking, singleRoom, BigDecimal.valueOf(100.00));
        assertThrows(IllegalStateException.class, br::calculateRoomCost);
    }

    @Test
    @DisplayName("BookingRoom: rejects null or negative roomRate")
    void testBookingRoomNullOrNegativeRateThrows() {
        assertThrows(IllegalArgumentException.class, () -> new BookingRoom(singleRoom, null));
        assertThrows(IllegalArgumentException.class, () -> new BookingRoom(singleRoom, BigDecimal.valueOf(-10.00)));

        BookingRoom br = new BookingRoom(singleRoom, BigDecimal.valueOf(100.00));
        assertThrows(IllegalArgumentException.class, () -> br.setRoomRate(null));
        assertThrows(IllegalArgumentException.class, () -> br.setRoomRate(BigDecimal.valueOf(-5.00)));
    }

    // =========================================================================
    // 5. BookingService addRoom / removeRoom Business Logic Tests
    // =========================================================================

    @Test
    @DisplayName("addRoom: adding an available room adds BookingRoom and wires relationships")
    void testAddRoom_Success() {
        Booking booking = createValidBooking(); // starts with singleRoom
        assertEquals(1, booking.getBookingRooms().size());

        bookingService.addRoom(booking, doubleRoom);

        assertEquals(2, booking.getBookingRooms().size());
        BookingRoom added = booking.getBookingRooms().get(1);
        assertEquals(doubleRoom.getRoomId(), added.getRoom().getRoomId());
        assertEquals(doubleRoom.getPrice(), added.getRoomRate());
        assertEquals(booking, added.getBooking());
    }

    @Test
    @DisplayName("addRoom: null room throws IllegalArgumentException")
    void testAddRoom_NullRoomThrows() {
        Booking booking = createValidBooking();
        assertThrows(IllegalArgumentException.class, () -> bookingService.addRoom(booking, null));
    }

    @Test
    @DisplayName("addRoom: adding already associated room throws IllegalStateException")
    void testAddRoom_AlreadyAssociatedThrows() {
        Booking booking = createValidBooking(); // singleRoom already inside
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, singleRoom));
    }

    @Test
    @DisplayName("addRoom: adding an unavailable room throws IllegalStateException")
    void testAddRoom_UnavailableRoomThrows() {
        Booking booking = createValidBooking();

        Room maintenanceRoom = new Room("R104", 2, BigDecimal.valueOf(150.00), RoomStatus.MAINTENANCE);
        maintenanceRoom.setRoomId(104);
        fakeRoomDAO.save(maintenanceRoom);
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, maintenanceRoom));

        Room occupiedRoom = new Room("R105", 2, BigDecimal.valueOf(150.00), RoomStatus.OCCUPIED);
        occupiedRoom.setRoomId(105);
        fakeRoomDAO.save(occupiedRoom);
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, occupiedRoom));
    }

    @Test
    @DisplayName("addRoom: adding a room that overlaps with another Booking throws IllegalStateException")
    void testAddRoom_OverlappingRoomThrows() {
        Booking booking = createValidBooking();
        fakeDAO.overlapResult = true; // simulate overlap in DB

        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, doubleRoom));
    }

    @Test
    @DisplayName("addRoom: adding a room to a non-modifiable Booking throws IllegalStateException")
    void testAddRoom_NonModifiableThrows() {
        Booking booking = createValidBooking();

        booking.setBookingStatus(BookingStatus.CANCELLED);
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, doubleRoom));

        booking.setBookingStatus(BookingStatus.COMPLETED);
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, doubleRoom));
    }

    @Test
    @DisplayName("addRoom: total amount is automatically recalculated")
    void testAddRoom_TotalRecalculation() {
        Booking booking = createValidBooking(); // 3 nights x 100 = 300.00
        assertEquals(new BigDecimal("300.00"), booking.getTotalAmount());

        // doubleRoom: 200/night x 3 nights = 600.00 -> New total = 900.00
        bookingService.addRoom(booking, doubleRoom);
        assertEquals(new BigDecimal("900.00"), booking.getTotalAmount());
    }

    @Test
    @DisplayName("removeRoom: success when conditions are met and total recalculated")
    void testRemoveRoom_Success() {
        Booking booking = createValidBooking(); // has singleRoom
        bookingService.addRoom(booking, doubleRoom); // has singleRoom (100) + doubleRoom (200) = 900 total
        assertEquals(new BigDecimal("900.00"), booking.getTotalAmount());

        // Remove singleRoom (101)
        bookingService.removeRoom(booking, 101);

        assertEquals(1, booking.getBookingRooms().size());
        assertEquals(doubleRoom.getRoomId(), booking.getBookingRooms().get(0).getRoom().getRoomId());
        // Remaining: 200 x 3 nights = 600.00
        assertEquals(new BigDecimal("600.00"), booking.getTotalAmount());
    }

    @Test
    @DisplayName("removeRoom: room not belonging to booking throws IllegalArgumentException")
    void testRemoveRoom_NotBelongingThrows() {
        Booking booking = createValidBooking();
        assertThrows(IllegalArgumentException.class, () -> bookingService.removeRoom(booking, 999));
    }

    @Test
    @DisplayName("removeRoom: attempting to remove the last remaining room throws IllegalStateException")
    void testRemoveRoom_LastRoomThrows() {
        Booking booking = createValidBooking(); // only 1 room inside
        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: insufficient capacity for remaining guests throws IllegalStateException")
    void testRemoveRoom_InsufficientCapacityThrows() {
        Booking booking = createValidBooking(); // singleRoom (capacity 1)
        bookingService.addRoom(booking, doubleRoom); // doubleRoom (capacity 2). Total capacity = 3.
        booking.setNumberOfGuests(3); // 3 guests

        // Attempting to remove doubleRoom leaves capacity 1, but we have 3 guests!
        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 102));
    }

    @Test
    @DisplayName("removeRoom: cancelled or completed booking throws IllegalStateException")
    void testRemoveRoom_CancelledOrCompletedThrows() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        booking.setBookingStatus(BookingStatus.CANCELLED);
        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));

        booking.setBookingStatus(BookingStatus.COMPLETED);
        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: removing room when booking has already started throws IllegalStateException")
    void testRemoveRoom_AlreadyStartedThrows() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        // Check-in in the past
        booking.setCheckInDate(LocalDate.now().minusDays(1));
        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: removing a room when check-in is exactly 3 days away throws IllegalStateException")
    void testRemoveRoom_Exactly3DaysAwayThrows() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        booking.setCheckInDate(LocalDate.now().plusDays(3));
        booking.setCheckOutDate(LocalDate.now().plusDays(6));

        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: removing a room when check-in is 2 days away throws IllegalStateException")
    void testRemoveRoom_2DaysAwayThrows() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        booking.setCheckInDate(LocalDate.now().plusDays(2));
        booking.setCheckOutDate(LocalDate.now().plusDays(5));

        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: removing a room when check-in is 1 day away throws IllegalStateException")
    void testRemoveRoom_1DayAwayThrows() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        booking.setCheckInDate(LocalDate.now().plusDays(1));
        booking.setCheckOutDate(LocalDate.now().plusDays(4));

        assertThrows(IllegalStateException.class, () -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: removing a room when check-in is more than 3 days away succeeds")
    void testRemoveRoom_MoreThan3DaysAwaySucceeds() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);

        booking.setCheckInDate(LocalDate.now().plusDays(4)); // 4 days > 3
        booking.setCheckOutDate(LocalDate.now().plusDays(7));

        assertDoesNotThrow(() -> bookingService.removeRoom(booking, 101));
    }

    @Test
    @DisplayName("removeRoom: persisted booking triggers DAO update on removeRoom")
    void testRemoveRoom_PersistedBookingTriggersDAOUpdate() {
        Booking booking = createValidBooking();
        bookingService.addRoom(booking, doubleRoom);
        booking.setBookingId(2001); // Mark as persisted

        int initialUpdateCount = fakeDAO.updateCallCount;
        bookingService.removeRoom(booking, 101);

        assertEquals(initialUpdateCount + 1, fakeDAO.updateCallCount);
    }

    // =========================================================================
    // 6. Association Entity Unit Tests & Extended Service Layer Tests
    // =========================================================================

    // --- BookingGuest Entity Tests ---

    @Test
    @DisplayName("BookingGuest: updateGuestRole with valid role updates role")
    void testBookingGuest_UpdateGuestRoleSuccess() {
        Guest guest = new Guest();
        BookingGuest bg = new BookingGuest(guest, "GUEST");

        bg.updateGuestRole("PRIMARY");
        assertEquals("PRIMARY", bg.getGuestRole());

        bg.updateGuestRole("  VIP  ");
        assertEquals("VIP", bg.getGuestRole());
    }

    @Test
    @DisplayName("BookingGuest: updateGuestRole rejects null or blank role")
    void testBookingGuest_UpdateGuestRoleRejectsNullOrBlank() {
        Guest guest = new Guest();
        BookingGuest bg = new BookingGuest(guest, "GUEST");

        assertThrows(IllegalArgumentException.class, () -> bg.updateGuestRole(null));
        assertThrows(IllegalArgumentException.class, () -> bg.updateGuestRole(""));
        assertThrows(IllegalArgumentException.class, () -> bg.updateGuestRole("   "));
    }

    @Test
    @DisplayName("BookingGuest: getGuestDetails and getBookingDetails return associated entities")
    void testBookingGuest_GetDetails() {
        Booking booking = new Booking();
        Guest guest = new Guest();
        BookingGuest bg = new BookingGuest(booking, guest, "GUEST");

        assertSame(guest, bg.getGuestDetails());
        assertSame(booking, bg.getBookingDetails());
    }

    // --- BookingPackage Entity Tests ---

    @Test
    @DisplayName("BookingPackage: calculatePackageCost returns package price with scale 2")
    void testBookingPackage_CalculatePackageCostSuccess() {
        Package pkg = new Package("All-Inclusive", "Full board", BigDecimal.valueOf(150.00));
        BookingPackage bp = new BookingPackage(pkg, BigDecimal.valueOf(150.00));

        assertEquals(new BigDecimal("150.00"), bp.calculatePackageCost());
    }

    @Test
    @DisplayName("BookingPackage: constructor rejects null or negative package price")
    void testBookingPackage_CalculatePackageCostRejectsInvalidPrice() {
        Package pkg = new Package("All-Inclusive", "Full board", BigDecimal.valueOf(150.00));

        assertThrows(IllegalArgumentException.class, () -> new BookingPackage(pkg, null));
        assertThrows(IllegalArgumentException.class, () -> new BookingPackage(pkg, BigDecimal.valueOf(-10.00)));

        BookingPackage bp = new BookingPackage(pkg, BigDecimal.valueOf(150.00));
        assertThrows(IllegalArgumentException.class, () -> bp.setPackagePrice(null));
        assertThrows(IllegalArgumentException.class, () -> bp.setPackagePrice(BigDecimal.valueOf(-5.00)));
    }

    @Test
    @DisplayName("BookingPackage: getPackageDetails and getBookingDetails return associated entities")
    void testBookingPackage_GetDetails() {
        Booking booking = new Booking();
        Package pkg = new Package("Spa", "Spa access", BigDecimal.valueOf(80.00));
        BookingPackage bp = new BookingPackage(booking, pkg, BigDecimal.valueOf(80.00));

        assertSame(pkg, bp.getPackageDetails());
        assertSame(booking, bp.getBookingDetails());
    }

    // --- BookingService (Entity) Tests ---

    @Test
    @DisplayName("BookingService Entity: calculateSubtotal calculates unitPrice * quantity")
    void testBookingServiceEntity_CalculateSubtotalSuccess() {
        Service srv = new Service("Laundry", "Wash and iron", BigDecimal.valueOf(12.50));
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                srv, 4, BigDecimal.valueOf(12.50), LocalDate.now().plusDays(6));

        // 4 x 12.50 = 50.00
        assertEquals(new BigDecimal("50.00"), bs.calculateSubtotal());
    }

    @Test
    @DisplayName("BookingService Entity: rejects invalid quantity or unitPrice")
    void testBookingServiceEntity_CalculateSubtotalRejectsInvalid() {
        Service srv = new Service("Laundry", "Wash", BigDecimal.valueOf(10.00));

        assertThrows(IllegalArgumentException.class, () ->
                new com.hotel.model.BookingService(srv, 0, BigDecimal.valueOf(10.00), LocalDate.now().plusDays(6)));
        assertThrows(IllegalArgumentException.class, () ->
                new com.hotel.model.BookingService(srv, -2, BigDecimal.valueOf(10.00), LocalDate.now().plusDays(6)));
        assertThrows(IllegalArgumentException.class, () ->
                new com.hotel.model.BookingService(srv, 1, null, LocalDate.now().plusDays(6)));
        assertThrows(IllegalArgumentException.class, () ->
                new com.hotel.model.BookingService(srv, 1, BigDecimal.valueOf(-5.00), LocalDate.now().plusDays(6)));
    }

    @Test
    @DisplayName("BookingService Entity: updateQuantity updates quantity successfully")
    void testBookingServiceEntity_UpdateQuantity() {
        Service srv = new Service("Gym", "Gym pass", BigDecimal.valueOf(25.00));
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                srv, 1, BigDecimal.valueOf(25.00), LocalDate.now().plusDays(6));

        bs.updateQuantity(3);
        assertEquals(3, bs.getQuantity());
        assertEquals(new BigDecimal("75.00"), bs.calculateSubtotal());

        assertThrows(IllegalArgumentException.class, () -> bs.updateQuantity(0));
        assertThrows(IllegalArgumentException.class, () -> bs.updateQuantity(-1));
    }

    @Test
    @DisplayName("BookingService Entity: getServiceDetails and getBookingDetails return associated entities")
    void testBookingServiceEntity_GetDetails() {
        Booking booking = new Booking();
        Service srv = new Service("Gym", "Pass", BigDecimal.valueOf(20.00));
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                booking, srv, 1, BigDecimal.valueOf(20.00), LocalDate.now().plusDays(6));

        assertSame(srv, bs.getServiceDetails());
        assertSame(booking, bs.getBookingDetails());
    }

    // --- BookingService (Service Layer) Tests for Packages, Services, and Guests ---

    @Test
    @DisplayName("BookingService Layer: updateGuestRole on booking updates role and persists")
    void testBookingService_UpdateGuestRole() {
        Booking booking = createValidBooking();
        booking.setBookingId(3001); // Persisted

        Guest guest = new Guest();
        guest.setId(10);
        bookingService.addGuest(booking, guest, "GUEST");

        int updateCount = fakeDAO.updateCallCount;
        bookingService.updateGuestRole(booking, 10, "VIP");

        BookingGuest bg = booking.getBookingGuests().get(0);
        assertEquals("VIP", bg.getGuestRole());
        assertEquals(updateCount + 1, fakeDAO.updateCallCount);

        // Non-associated guest throws
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.updateGuestRole(booking, 999, "PRIMARY")
        );
    }

    @Test
    @DisplayName("BookingService Layer: addPackage rejects duplicate package")
    void testBookingService_AddDuplicatePackageThrows() {
        Booking booking = createValidBooking();
        Package pkg = new Package("Romantic", "Wine and flowers", BigDecimal.valueOf(100.00));
        pkg.setPackageId(10);
        fakePackageDAO.save(pkg);

        bookingService.addPackage(booking, pkg);
        assertEquals(1, booking.getBookingPackages().size());

        assertThrows(IllegalStateException.class, () ->
                bookingService.addPackage(booking, pkg)
        );
    }

    @Test
    @DisplayName("BookingService Layer: removePackage removes package and recalculates total")
    void testBookingService_RemovePackage() {
        Booking booking = createValidBooking(); // 300.00
        booking.setBookingId(3002);

        Package pkg = new Package("Romantic", "Wine and flowers", BigDecimal.valueOf(100.00));
        pkg.setPackageId(20);
        fakePackageDAO.save(pkg);

        bookingService.addPackage(booking, pkg); // 300 + 100 = 400.00
        assertEquals(new BigDecimal("400.00"), booking.getTotalAmount());

        int updateCount = fakeDAO.updateCallCount;
        bookingService.removePackage(booking, 20);

        assertEquals(0, booking.getBookingPackages().size());
        assertEquals(new BigDecimal("300.00"), booking.getTotalAmount());
        assertEquals(updateCount + 1, fakeDAO.updateCallCount);

        assertThrows(IllegalArgumentException.class, () ->
                bookingService.removePackage(booking, 20)
        );
    }

    @Test
    @DisplayName("BookingService Layer: updateServiceQuantity updates quantity and recalculates total")
    void testBookingService_UpdateServiceQuantity() {
        Booking booking = createValidBooking(); // 300.00
        booking.setBookingId(3003);

        Service srv = new Service("Spa", "Massage", BigDecimal.valueOf(50.00));
        srv.setServiceId(40);
        fakeServiceDAO.save(srv);

        bookingService.addService(booking, srv, 1); // 300 + 50 = 350.00
        assertEquals(new BigDecimal("350.00"), booking.getTotalAmount());
        int bookingServiceId = booking.getBookingServices().get(0).getBookingServiceId();
        assertTrue(bookingServiceId > 0);

        int updateCount = fakeDAO.updateCallCount;
        bookingService.updateServiceQuantity(booking, bookingServiceId, 3); // 300 + (3 * 50) = 450.00

        assertEquals(new BigDecimal("450.00"), booking.getTotalAmount());
        assertEquals(3, booking.getBookingServices().get(0).getQuantity());
        assertEquals(updateCount + 1, fakeDAO.updateCallCount);

        // Invalid quantity or ID throws
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.updateServiceQuantity(booking, bookingServiceId, 0)
        );
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.updateServiceQuantity(booking, 0, 2)
        );
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.updateServiceQuantity(booking, 999, 2)
        );
    }

    @Test
    @DisplayName("BookingService Layer: removeService removes service and recalculates total")
    void testBookingService_RemoveService() {
        Booking booking = createValidBooking(); // 300.00
        booking.setBookingId(3004);

        Service srv = new Service("Airport Transfer", "Shuttle", BigDecimal.valueOf(60.00));
        srv.setServiceId(50);
        fakeServiceDAO.save(srv);

        bookingService.addService(booking, srv, 2); // 300 + 120 = 420.00
        assertEquals(new BigDecimal("420.00"), booking.getTotalAmount());
        int bookingServiceId = booking.getBookingServices().get(0).getBookingServiceId();
        assertTrue(bookingServiceId > 0);

        int updateCount = fakeDAO.updateCallCount;
        bookingService.removeService(booking, bookingServiceId);

        assertEquals(0, booking.getBookingServices().size());
        assertEquals(new BigDecimal("300.00"), booking.getTotalAmount());
        assertEquals(updateCount + 1, fakeDAO.updateCallCount);

        assertThrows(IllegalArgumentException.class, () ->
                bookingService.removeService(booking, bookingServiceId)
        );
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.removeService(booking, 0)
        );
    }

    @Test
    @DisplayName("BookingService Layer: cancelled or completed booking rejects all modifications")
    void testBookingService_ModifiableChecksOnAllAssociations() {
        Booking cancelled = createValidBooking();
        cancelled.setBookingStatus(BookingStatus.CANCELLED);

        Guest guest = new Guest();
        Package pkg = new Package("P", "D", BigDecimal.valueOf(20.00));
        pkg.setPackageId(1);
        fakePackageDAO.save(pkg);

        Service srv = new Service("S", "D", BigDecimal.valueOf(10.00));
        srv.setServiceId(1);
        fakeServiceDAO.save(srv);

        assertThrows(IllegalStateException.class, () -> bookingService.addGuest(cancelled, guest));
        assertThrows(IllegalStateException.class, () -> bookingService.updateGuestRole(cancelled, 1, "VIP"));
        assertThrows(IllegalStateException.class, () -> bookingService.addPackage(cancelled, pkg));
        assertThrows(IllegalStateException.class, () -> bookingService.removePackage(cancelled, 1));
        assertThrows(IllegalStateException.class, () -> bookingService.addService(cancelled, srv, 1));
        assertThrows(IllegalStateException.class, () -> bookingService.updateServiceQuantity(cancelled, 1, 2));
        assertThrows(IllegalStateException.class, () -> bookingService.removeService(cancelled, 1));

        Booking completed = createValidBooking();
        completed.setBookingStatus(BookingStatus.COMPLETED);

        assertThrows(IllegalStateException.class, () -> bookingService.addGuest(completed, guest));
        assertThrows(IllegalStateException.class, () -> bookingService.updateGuestRole(completed, 1, "VIP"));
        assertThrows(IllegalStateException.class, () -> bookingService.addPackage(completed, pkg));
        assertThrows(IllegalStateException.class, () -> bookingService.removePackage(completed, 1));
        assertThrows(IllegalStateException.class, () -> bookingService.addService(completed, srv, 1));
        assertThrows(IllegalStateException.class, () -> bookingService.updateServiceQuantity(completed, 1, 2));
        assertThrows(IllegalStateException.class, () -> bookingService.removeService(completed, 1));
    }

    // =========================================================================
    // 7. Approved Scoped Fixes: Authoritative Validation, Status, Capacity, Dates & Price Tests
    // =========================================================================

    @Test
    @DisplayName("1. validateBooking: rejects duplicate room associations within the same booking")
    void testValidateBooking_RejectsDuplicateRoomAssociations() {
        Booking booking = createValidBooking();
        // Add another BookingRoom referencing singleRoom (ID 101)
        BookingRoom duplicateBr = new BookingRoom(singleRoom, singleRoom.getPrice());
        booking.getBookingRooms().add(duplicateBr);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("Duplicate room"), "Expected duplicate room error, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("2. validateBooking: rejects missing room in database")
    void testValidateBooking_RejectsMissingRoomInDatabase() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-MISSING-ROOM");
        booking.setCheckInDate(LocalDate.now().plusDays(5));
        booking.setCheckOutDate(LocalDate.now().plusDays(8));
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        Room unpersistedRoom = new Room("R999", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        unpersistedRoom.setRoomId(999); // Not in fakeRoomDAO
        BookingRoom br = new BookingRoom(unpersistedRoom, unpersistedRoom.getPrice());
        booking.getBookingRooms().add(br);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("Room not found in database"), "Expected room not found, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("3. validateBooking: rejects null or unassociated room")
    void testValidateBooking_RejectsNullOrUnassociatedRoom() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-INVALID-ROOM");
        booking.setCheckInDate(LocalDate.now().plusDays(5));
        booking.setCheckOutDate(LocalDate.now().plusDays(8));
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        // Room without positive ID
        Room invalidRoom = new Room("R000", 2, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        invalidRoom.setRoomId(0);
        BookingRoom br = new BookingRoom(invalidRoom, invalidRoom.getPrice());
        booking.getBookingRooms().add(br);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("invalid or unassociated room"), "Expected invalid room error, got: " + ex.getMessage());
    }

    @Test
    @DisplayName("4. M-1: rejects room with OCCUPIED status across addRoom, createBooking, updateBooking, confirm")
    void testM1_RejectsRoomWithOccupiedStatusAcrossOperations() {
        Room occupiedRoom = new Room("R-OCC", 2, BigDecimal.valueOf(150.00), RoomStatus.OCCUPIED);
        occupiedRoom.setRoomId(204);
        fakeRoomDAO.save(occupiedRoom);

        // a) addRoom
        Booking booking = createValidBooking();
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, occupiedRoom));

        // b) createBooking
        Booking bCreate = new Booking();
        bCreate.setBookingReference("REF-OCC-1");
        bCreate.setCheckInDate(LocalDate.now().plusDays(10));
        bCreate.setCheckOutDate(LocalDate.now().plusDays(13));
        bCreate.setNumberOfGuests(1);
        bCreate.setBookingStatus(BookingStatus.PENDING);
        bCreate.getBookingRooms().add(new BookingRoom(occupiedRoom, occupiedRoom.getPrice()));
        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(bCreate));

        // c) updateBooking
        bCreate.setBookingId(401);
        assertThrows(IllegalStateException.class, () -> bookingService.updateBooking(bCreate));

        // d) confirm
        assertThrows(IllegalStateException.class, () -> bookingService.confirm(bCreate));
    }

    @Test
    @DisplayName("5. M-1: rejects room with MAINTENANCE status across addRoom, createBooking, updateBooking, confirm")
    void testM1_RejectsRoomWithMaintenanceStatusAcrossOperations() {
        Room maintRoom = new Room("R-MNT", 2, BigDecimal.valueOf(150.00), RoomStatus.MAINTENANCE);
        maintRoom.setRoomId(205);
        fakeRoomDAO.save(maintRoom);

        // a) addRoom
        Booking booking = createValidBooking();
        assertThrows(IllegalStateException.class, () -> bookingService.addRoom(booking, maintRoom));

        // b) createBooking
        Booking bCreate = new Booking();
        bCreate.setBookingReference("REF-MNT-1");
        bCreate.setCheckInDate(LocalDate.now().plusDays(10));
        bCreate.setCheckOutDate(LocalDate.now().plusDays(13));
        bCreate.setNumberOfGuests(1);
        bCreate.setBookingStatus(BookingStatus.PENDING);
        bCreate.getBookingRooms().add(new BookingRoom(maintRoom, maintRoom.getPrice()));
        assertThrows(IllegalStateException.class, () -> bookingService.createBooking(bCreate));

        // c) updateBooking
        bCreate.setBookingId(402);
        assertThrows(IllegalStateException.class, () -> bookingService.updateBooking(bCreate));

        // d) confirm
        assertThrows(IllegalStateException.class, () -> bookingService.confirm(bCreate));
    }

    @Test
    @DisplayName("6. M-1: updateBooking and confirm explicitly pass current bookingId as excludeBookingId to existsOverlap")
    void testM1_UpdateAndConfirmExcludeCurrentBooking() {
        int testBookingId = 500;
        Booking booking = createValidBooking();
        booking.setBookingId(testBookingId);
        booking.setBookingStatus(BookingStatus.PENDING);

        // 1. Verify updateBooking passes testBookingId as excludeBookingId
        bookingService.updateBooking(booking);
        assertEquals(testBookingId, fakeDAO.lastExcludedBookingId,
                "updateBooking must pass booking.getBookingId() to existsOverlap");

        // Reset tracker
        fakeDAO.lastExcludedBookingId = -1;

        // 2. Verify confirm passes testBookingId as excludeBookingId
        bookingService.confirm(booking);
        assertEquals(testBookingId, fakeDAO.lastExcludedBookingId,
                "confirm must pass booking.getBookingId() to existsOverlap");
    }

    @Test
    @DisplayName("7. M-9: validateBooking enforces numberOfGuests > 0, registeredGuests <= numberOfGuests, and numberOfGuests <= totalCapacity")
    void testM9_ValidateBookingEnforcesAllThreeGuestConditions() {
        Booking booking = createValidBooking();

        // 7a: numberOfGuests <= 0
        booking.setNumberOfGuests(0);
        IllegalArgumentException ex0 = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex0.getMessage().contains("greater than zero"));

        // 7b: registeredGuests > numberOfGuests
        booking.setNumberOfGuests(1);
        Guest g1 = new Guest();
        g1.setId(101);
        Guest g2 = new Guest();
        g2.setId(102);
        booking.getBookingGuests().add(new BookingGuest(booking, g1, "GUEST"));
        booking.getBookingGuests().add(new BookingGuest(booking, g2, "GUEST"));

        IllegalArgumentException exReg = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(exReg.getMessage().contains("exceed declared numberOfGuests"));

        // 7c: numberOfGuests > totalCapacity (singleRoom capacity = 1)
        booking.getBookingGuests().clear();
        booking.setNumberOfGuests(2);
        IllegalArgumentException exCap = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(exCap.getMessage().contains("exceeds total room capacity"));
    }

    @Test
    @DisplayName("8. M-9: addGuest validates resulting guest count against authoritative room capacity and declared numberOfGuests")
    void testM9_AddGuestValidatesResultingCountAndAuthoritativeCapacity() {
        Booking booking = createValidBooking(); // singleRoom has authoritative capacity 1
        booking.setNumberOfGuests(1);

        Guest g1 = new Guest();
        g1.setId(1);
        bookingService.addGuest(booking, g1, "GUEST");

        Guest g2 = new Guest();
        g2.setId(2);

        // Resulting guest count (2) exceeds declared numberOfGuests (1) and capacity (1)
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                bookingService.addGuest(booking, g2, "GUEST")
        );
        assertTrue(ex.getMessage().contains("resulting guest count (2) exceeds"));
    }

    @Test
    @DisplayName("9. M-3: addService allows multiple independent orders of the same service on the same date")
    void testM3_AddServiceAllowsRepeatedOrdersOnSameDate() {
        Booking booking = createValidBooking();
        Service srv = new Service("Laundry", "Shirt washing", BigDecimal.valueOf(20.00));
        srv.setServiceId(60);
        fakeServiceDAO.save(srv);

        LocalDate orderDate = booking.getCheckInDate().plusDays(1);

        // Order 1: 2 shirts on orderDate
        bookingService.addService(booking, srv, 2, orderDate);
        // Order 2: 3 shirts on the SAME orderDate
        bookingService.addService(booking, srv, 3, orderDate);

        assertEquals(2, booking.getBookingServices().size(), "Both service orders must exist independently");
        // Total = 300 (room) + (2 * 20) + (3 * 20) = 400.00
        assertEquals(new BigDecimal("400.00"), booking.getTotalAmount());
    }

    @Test
    @DisplayName("10. M-3: addService date validation and defaulting to checkInDate")
    void testM3_AddServiceDateValidationAndDefaulting() {
        Booking booking = createValidBooking();
        Service srv = new Service("Spa", "Massage", BigDecimal.valueOf(50.00));
        srv.setServiceId(70);
        fakeServiceDAO.save(srv);

        // 10a: Defaulting when omitted uses checkInDate
        bookingService.addService(booking, srv, 1);
        assertEquals(booking.getCheckInDate(), booking.getBookingServices().get(0).getServiceDate());

        // 10b: Rejection if checkInDate is null and omitted
        Booking noDateBooking = new Booking();
        assertThrows(IllegalArgumentException.class, () -> bookingService.addService(noDateBooking, srv, 1));

        // 10c: Rejection when serviceDate < checkInDate
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(booking, srv, 1, booking.getCheckInDate().minusDays(1))
        );

        // 10d: Rejection when serviceDate >= checkOutDate (on checkout day)
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(booking, srv, 1, booking.getCheckOutDate())
        );
    }

    @Test
    @DisplayName("11. M-4: addRoom snapshots authoritative price from roomDAO, ignoring caller mutated price")
    void testM4_AddRoomSnapshotsAuthoritativePriceFromDAO() {
        Booking booking = createValidBooking(); // starts with singleRoom

        // Caller mutates doubleRoom price in memory to 0.00
        Room mutatedRoom = new Room("R102", 2, BigDecimal.ZERO, RoomStatus.AVAILABLE);
        mutatedRoom.setRoomId(102); // fakeRoomDAO has price 200.00 for ID 102

        bookingService.addRoom(booking, mutatedRoom);

        BookingRoom br = booking.getBookingRooms().get(1);
        assertEquals(0, new BigDecimal("200.00").compareTo(br.getRoomRate()),
                "Must snapshot persisted price (200.00) from DAO, not caller's 0.00");
    }

    @Test
    @DisplayName("12. M-4: addPackage and addService snapshot authoritative price from DAO, ignoring caller mutated price")
    void testM4_AddPackageAndServiceSnapshotAuthoritativePriceFromDAO() {
        Booking booking = createValidBooking();

        // 12a: Package price snapshot
        Package persistedPkg = new Package("Deluxe", "VIP pack", BigDecimal.valueOf(150.00));
        persistedPkg.setPackageId(80);
        fakePackageDAO.save(persistedPkg);

        Package mutatedPkg = new Package("Deluxe", "VIP pack", BigDecimal.ZERO);
        mutatedPkg.setPackageId(80);

        bookingService.addPackage(booking, mutatedPkg);
        assertEquals(0, new BigDecimal("150.00").compareTo(booking.getBookingPackages().get(0).getPackagePrice()));

        // 12b: Service price snapshot
        Service persistedSrv = new Service("Dining", "Buffet", BigDecimal.valueOf(45.00));
        persistedSrv.setServiceId(90);
        fakeServiceDAO.save(persistedSrv);

        Service mutatedSrv = new Service("Dining", "Buffet", BigDecimal.ZERO);
        mutatedSrv.setServiceId(90);

        bookingService.addService(booking, mutatedSrv, 1);
        assertEquals(0, new BigDecimal("45.00").compareTo(booking.getBookingServices().get(0).getUnitPrice()));
    }

    @Test
    @DisplayName("13. addGuest on existing confirmed booking allows OCCUPIED room to resolve capacity")
    void testAddGuest_AllowsOccupiedRoomForExistingBooking() {
        Booking booking = createValidBooking();
        booking.setBookingId(801);
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setNumberOfGuests(2); // room capacity = 1 currently

        // Add doubleRoom (capacity 2) to authoritative DB with status OCCUPIED (guest currently checked in)
        Room occRoom = new Room("R102-OCC", 2, BigDecimal.valueOf(200.00), RoomStatus.OCCUPIED);
        occRoom.setRoomId(102);
        fakeRoomDAO.save(occRoom);

        BookingRoom br2 = new BookingRoom(occRoom, occRoom.getPrice());
        br2.setBooking(booking);
        booking.getBookingRooms().add(br2);

        // Authoritative capacity = 1 (singleRoom) + 2 (doubleRoom) = 3
        Guest g1 = new Guest();
        g1.setId(501);

        // Must succeed without throwing IllegalStateException for OCCUPIED room!
        assertDoesNotThrow(() -> bookingService.addGuest(booking, g1, "GUEST"));
        assertEquals(1, booking.getBookingGuests().size());
    }

    @Test
    @DisplayName("14. validateAssociationsNotNull rejects null association entries before wiring")
    void testValidateAssociationsNotNull() {
        Booking bRoomsNull = createValidBooking();
        bRoomsNull.getBookingRooms().add(null);

        IllegalArgumentException exRooms = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(bRoomsNull)
        );
        assertTrue(exRooms.getMessage().contains("null BookingRoom entry"));

        Booking bPkgNull = createValidBooking();
        bPkgNull.getBookingPackages().add(null);
        IllegalArgumentException exPkg = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(bPkgNull)
        );
        assertTrue(exPkg.getMessage().contains("null BookingPackage entry"));

        Booking bSrvNull = createValidBooking();
        bSrvNull.getBookingServices().add(null);
        IllegalArgumentException exSrv = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(bSrvNull)
        );
        assertTrue(exSrv.getMessage().contains("null BookingService entry"));

        Booking bGuestNull = createValidBooking();
        bGuestNull.getBookingGuests().add(null);
        IllegalArgumentException exGuest = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(bGuestNull)
        );
        assertTrue(exGuest.getMessage().contains("null BookingGuest entry"));
    }

    @Test
    @DisplayName("15. addRoom rejects missing or invalid check-in / check-out dates")
    void testAddRoom_RejectsMissingOrInvalidDates() {
        Booking bNoDates = new Booking();
        bNoDates.setBookingReference("REF-NODATE");

        IllegalArgumentException exNoDate = assertThrows(IllegalArgumentException.class, () ->
                bookingService.addRoom(bNoDates, doubleRoom)
        );
        assertTrue(exNoDate.getMessage().contains("valid check-in and check-out dates"));

        Booking bInvalidDates = new Booking();
        bInvalidDates.setBookingReference("REF-INVDATE");
        bInvalidDates.setCheckInDate(LocalDate.now().plusDays(5));
        bInvalidDates.setCheckOutDate(LocalDate.now().plusDays(3)); // checkOut < checkIn

        IllegalArgumentException exInv = assertThrows(IllegalArgumentException.class, () ->
                bookingService.addRoom(bInvalidDates, doubleRoom)
        );
        assertTrue(exInv.getMessage().contains("Check-in date must be before check-out date"));
    }

    @Test
    @DisplayName("16. Null collection safety in addGuest, addRoom, and addPackage")
    void testNullCollectionSafetyInAddMethods() {
        Booking bNullCols = new Booking();
        bNullCols.setBookingReference("REF-NULL-COLS");
        bNullCols.setCheckInDate(LocalDate.now().plusDays(5));
        bNullCols.setCheckOutDate(LocalDate.now().plusDays(8));
        bNullCols.setBookingRooms(null);
        bNullCols.setBookingPackages(null);
        bNullCols.setBookingGuests(null);
        bNullCols.setBookingServices(null);

        // addRoom initializes null bookingRooms
        assertDoesNotThrow(() -> bookingService.addRoom(bNullCols, singleRoom));
        assertNotNull(bNullCols.getBookingRooms());
        assertEquals(1, bNullCols.getBookingRooms().size());

        // addPackage initializes null bookingPackages
        Package pkg = new Package("P", "D", BigDecimal.valueOf(50.00));
        pkg.setPackageId(85);
        fakePackageDAO.save(pkg);
        assertDoesNotThrow(() -> bookingService.addPackage(bNullCols, pkg));
        assertNotNull(bNullCols.getBookingPackages());
        assertEquals(1, bNullCols.getBookingPackages().size());

        // addGuest initializes null bookingGuests
        bNullCols.setNumberOfGuests(1);
        Guest g = new Guest();
        g.setId(601);
        assertDoesNotThrow(() -> bookingService.addGuest(bNullCols, g));
        assertNotNull(bNullCols.getBookingGuests());
        assertEquals(1, bNullCols.getBookingGuests().size());
    }

    @Test
    @DisplayName("17. getBookingById and getAllBookings retrievals")
    void testGetBookingByIdAndAllBookings() {
        Booking booking = createValidBooking();
        booking.setBookingId(1);
        fakeDAO.save(booking);

        Booking retrieved = bookingService.getBookingById(1);
        assertNotNull(retrieved);
        assertEquals("REF-UNIT-001", retrieved.getBookingReference());

        assertNull(bookingService.getBookingById(999));
        assertEquals(1, bookingService.getAllBookings().size());
    }

    @Test
    @DisplayName("18. deleteBooking blocks deletion when historical Stay, Invoice, or Payment records exist")
    void testDeleteBooking_ProtectedByHistoricalRecords() {
        Booking bWithStay = createValidBooking();
        bWithStay.setBookingId(201);
        fakeDAO.save(bWithStay);
        Guest guest = new Guest("A", "B", "010", "a@b.com", "NID1");
        guest.setGuestId(1);
        fakeStayDAO.save(new Stay(bWithStay, singleRoom, guest, java.time.LocalDateTime.now()));
        IllegalStateException exStay = assertThrows(IllegalStateException.class, () -> bookingService.deleteBooking(201));
        assertTrue(exStay.getMessage().contains("Stay"));
        assertNotNull(fakeDAO.findById(201));

        Booking bWithInvoice = createValidBooking();
        bWithInvoice.setBookingId(202);
        fakeDAO.save(bWithInvoice);
        Invoice inv = new Invoice();
        inv.generateInvoice(bWithInvoice);
        fakeInvoiceDAO.save(inv);
        IllegalStateException exInv = assertThrows(IllegalStateException.class, () -> bookingService.deleteBooking(202));
        assertTrue(exInv.getMessage().contains("Invoice"));
        assertNotNull(fakeDAO.findById(202));

        Booking bWithPayment = createValidBooking();
        bWithPayment.setBookingId(203);
        fakeDAO.save(bWithPayment);
        fakePaymentDAO.save(new Payment(bWithPayment, BigDecimal.valueOf(50.00), com.hotel.model.enums.PaymentMethod.CASH));
        IllegalStateException exPay = assertThrows(IllegalStateException.class, () -> bookingService.deleteBooking(203));
        assertTrue(exPay.getMessage().contains("Payment"));
        assertNotNull(fakeDAO.findById(203));

        Booking cleanBooking = createValidBooking();
        cleanBooking.setBookingId(204);
        fakeDAO.save(cleanBooking);
        assertDoesNotThrow(() -> bookingService.deleteBooking(204));
        assertNull(fakeDAO.findById(204));
    }

    @Test
    @DisplayName("F-09: Duplicate bookingReference is rejected on createBooking and updateBooking")
    void testBookingService_DuplicateBookingReferenceRejected() {
        Booking first = createValidBooking();
        first.setBookingId(501);
        first.setBookingReference("BK-UNIQUE-501");
        bookingService.createBooking(first);

        Booking duplicate = createValidBooking();
        duplicate.setBookingId(502);
        duplicate.setBookingReference("  bk-unique-501  ");
        IllegalStateException dupCreateEx = assertThrows(IllegalStateException.class,
                () -> bookingService.createBooking(duplicate));
        assertTrue(dupCreateEx.getMessage().contains("already exists"));

        Booking second = createValidBooking();
        second.setBookingId(502);
        second.setBookingReference("BK-UNIQUE-502");
        bookingService.createBooking(second);

        // Updating second booking to use first booking's reference must fail
        second.setBookingReference("BK-UNIQUE-501");
        assertThrows(IllegalStateException.class, () -> bookingService.updateBooking(second));

        // Updating second booking while retaining its own reference must succeed
        second.setBookingReference("BK-UNIQUE-502");
        assertDoesNotThrow(() -> bookingService.updateBooking(second));
    }

    @Test
    @DisplayName("F-10: Duplicate services on different dates are updated and removed individually by bookingServiceId")
    void testBookingService_DuplicateServicesOnDifferentDates_TargetedByBookingServiceId() {
        Booking booking = createValidBooking(); // 3 nights * 100.00 = 300.00
        booking.setBookingId(6001);

        Service laundry = new Service("Laundry", "Express Laundry", BigDecimal.valueOf(30.00));
        laundry.setServiceId(70);
        fakeServiceDAO.save(laundry);

        LocalDate day1 = booking.getCheckInDate();
        LocalDate day2 = booking.getCheckInDate().plusDays(1);

        bookingService.addService(booking, laundry, 1, day1); // +30.00 -> 330.00
        bookingService.addService(booking, laundry, 2, day2); // +60.00 -> 390.00
        assertEquals(2, booking.getBookingServices().size());
        assertEquals(new BigDecimal("390.00"), booking.getTotalAmount());

        com.hotel.model.BookingService entryDay1 = booking.getBookingServices().get(0);
        com.hotel.model.BookingService entryDay2 = booking.getBookingServices().get(1);
        assertNotEquals(entryDay1.getBookingServiceId(), entryDay2.getBookingServiceId());

        // Update ONLY the second entry (day2) quantity from 2 to 4 (+60.00 -> 450.00)
        bookingService.updateServiceQuantity(booking, entryDay2.getBookingServiceId(), 4);
        assertEquals(1, entryDay1.getQuantity(), "Day 1 entry quantity must remain untouched");
        assertEquals(4, entryDay2.getQuantity(), "Day 2 entry quantity must be updated to 4");
        assertEquals(new BigDecimal("450.00"), booking.getTotalAmount());

        // Reject entry whose owner is a different booking
        Booking otherBooking = createValidBooking();
        otherBooking.setBookingId(6002);
        com.hotel.model.BookingService foreignEntry = new com.hotel.model.BookingService(
                otherBooking, laundry, 1, BigDecimal.valueOf(30.00), day1);
        foreignEntry.setBookingServiceId(9999);
        booking.getBookingServices().add(foreignEntry);
        assertThrows(IllegalArgumentException.class,
                () -> bookingService.updateServiceQuantity(booking, 9999, 2));
        assertThrows(IllegalArgumentException.class,
                () -> bookingService.removeService(booking, 9999));
        booking.getBookingServices().remove(foreignEntry);

        // Remove ONLY the first entry (day1); second entry (day2) must remain
        bookingService.removeService(booking, entryDay1.getBookingServiceId());
        assertEquals(1, booking.getBookingServices().size());
        assertEquals(entryDay2.getBookingServiceId(), booking.getBookingServices().get(0).getBookingServiceId());
        assertEquals(day2, booking.getBookingServices().get(0).getServiceDate());
        assertEquals(new BigDecimal("420.00"), booking.getTotalAmount());
    }

    // =========================================================================
    // In-memory fake DAOs for Unit Testing without database dependencies
    // =========================================================================

    private static class FakeBookingDAO implements IBookingDAO {
        int saveCallCount = 0;
        int updateCallCount = 0;
        boolean overlapResult = false;
        int lastExcludedBookingId = -1;
        private int nextBookingServiceId = 1;
        private final List<Booking> store = new ArrayList<>();

        private void assignBookingServiceIds(Booking entity) {
            if (entity != null && entity.getBookingServices() != null) {
                for (com.hotel.model.BookingService bs : entity.getBookingServices()) {
                    if (bs != null && bs.getBookingServiceId() <= 0) {
                        bs.setBookingServiceId(nextBookingServiceId++);
                    }
                }
            }
        }

        @Override
        public void save(Booking entity) {
            saveCallCount++;
            assignBookingServiceIds(entity);
            store.add(entity);
        }

        @Override
        public Booking findById(int id) {
            return store.stream().filter(b -> b.getBookingId() == id).findFirst().orElse(null);
        }

        @Override
        public List<Booking> findAll() {
            return new ArrayList<>(store);
        }

        @Override
        public Booking update(Booking entity) {
            updateCallCount++;
            assignBookingServiceIds(entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            store.removeIf(b -> b.getBookingId() == id);
        }

        @Override
        public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
            this.lastExcludedBookingId = excludeBookingId;
            return overlapResult;
        }

        @Override
        public boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate) {
            return overlapResult;
        }

        @Override
        public boolean hasBookingHistory(int roomId) {
            return false;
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
            if (bookingReference == null || bookingReference.trim().isEmpty()) {
                return false;
            }
            String target = bookingReference.trim();
            return store.stream().anyMatch(b -> b != null
                    && b.getBookingId() != excludeBookingId
                    && b.getBookingReference() != null
                    && b.getBookingReference().trim().equalsIgnoreCase(target));
        }
    }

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
                if (item instanceof Package && ((Package) item).getPackageId() == id) {
                    return item;
                }
                if (item instanceof Service && ((Service) item).getServiceId() == id) {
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
