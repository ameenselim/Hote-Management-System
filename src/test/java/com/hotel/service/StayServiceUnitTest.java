package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IGenericDAO;
import com.hotel.Idao.IGuestDAO;
import com.hotel.model.*;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StayServiceUnitTest {

    private FakeInvoiceDAO invoiceDAO;
    private FakeStayDAO stayDAO;
    private InMemoryBookingDAO bookingDAO;
    private InMemoryRoomDAO roomDAO;
    private InMemoryGuestDAO guestDAO;
    private FakePaymentDAO paymentDAO;
    private FakeRefundDAO refundDAO;
    private InvoiceService invoiceService;
    private StayService stayService;

    private Room room1;
    private Room room2;
    private Guest guest1;
    private Guest guest2;
    private Guest outsiderGuest;
    private Room outsiderRoom;

    @BeforeEach
    void setUp() {
        invoiceDAO = new FakeInvoiceDAO();
        stayDAO = new FakeStayDAO(invoiceDAO);
        bookingDAO = new InMemoryBookingDAO();
        roomDAO = new InMemoryRoomDAO();
        guestDAO = new InMemoryGuestDAO();
        paymentDAO = new FakePaymentDAO(invoiceDAO);
        refundDAO = new FakeRefundDAO(paymentDAO, invoiceDAO);
        invoiceService = new InvoiceService(invoiceDAO, bookingDAO, stayDAO, paymentDAO, refundDAO);
        stayService = new StayService(stayDAO, bookingDAO, roomDAO, guestDAO, invoiceDAO, invoiceService);

        room1 = new Room("101", 2, new BigDecimal("120.00"), RoomStatus.AVAILABLE);
        room1.setRoomId(1);
        roomDAO.save(room1);

        room2 = new Room("102", 2, new BigDecimal("200.00"), RoomStatus.MAINTENANCE);
        room2.setRoomId(2);
        roomDAO.save(room2);

        outsiderRoom = new Room("999", 2, new BigDecimal("300.00"), RoomStatus.AVAILABLE);
        outsiderRoom.setRoomId(99);
        roomDAO.save(outsiderRoom);

        guest1 = new Guest("Alice", "One", "01011111111", "a1@test.com", "NID1");
        guest1.setGuestId(1);
        guestDAO.save(guest1);

        guest2 = new Guest("Bob", "Two", "01022222222", "b2@test.com", "NID2");
        guest2.setGuestId(2);
        guestDAO.save(guest2);

        outsiderGuest = new Guest("Eve", "Out", "01099999999", "eve@test.com", "NID99");
        outsiderGuest.setGuestId(99);
        guestDAO.save(outsiderGuest);
    }

    private Booking createConfirmedBooking(int id, LocalDate checkIn, LocalDate checkOut) {
        Booking b = new Booking();
        b.setBookingId(id);
        b.setBookingReference("REF-" + id);
        b.setCheckInDate(checkIn);
        b.setCheckOutDate(checkOut);
        b.setNumberOfGuests(2);
        b.setBookingStatus(BookingStatus.CONFIRMED);

        b.getBookingRooms().add(new BookingRoom(b, room1, room1.getPrice()));
        b.getBookingGuests().add(new BookingGuest(b, guest1, "PRIMARY"));
        b.getBookingGuests().add(new BookingGuest(b, guest2, "GUEST"));
        bookingDAO.save(b);
        return b;
    }

    @Test
    @DisplayName("Valid check-in on checkInDate succeeds without modifying RoomStatus")
    void testCheckIn_OnCheckInDate_DoesNotModifyRoomStatus() {
        LocalDate today = LocalDate.now();
        Booking booking = createConfirmedBooking(1, today, today.plusDays(3));
        RoomStatus initialStatus = room1.getRoomStatus();

        Stay stay = stayService.checkIn(1, 1, 1, today.atTime(14, 0));

        assertNotNull(stay);
        assertTrue(stay.getStayId() > 0);
        assertTrue(stay.isActive());
        assertEquals(initialStatus, room1.getRoomStatus(), "RoomStatus must NEVER change on check-in");
    }

    @Test
    @DisplayName("Check-in allowed day before checkOutDate and rejected before checkInDate, on checkOutDate, and after checkOutDate")
    void testCheckIn_DateBoundaries() {
        LocalDate checkIn = LocalDate.of(2026, 6, 10);
        LocalDate checkOut = LocalDate.of(2026, 6, 13);
        createConfirmedBooking(2, checkIn, checkOut);

        // Before checkInDate -> rejected
        assertThrows(IllegalStateException.class,
                () -> stayService.checkIn(2, 1, 1, checkIn.minusDays(1).atTime(12, 0)));

        // On checkOutDate -> rejected (must satisfy checkInDate <= today < checkOutDate)
        assertThrows(IllegalStateException.class,
                () -> stayService.checkIn(2, 1, 1, checkOut.atTime(10, 0)));

        // After checkOutDate -> rejected
        assertThrows(IllegalStateException.class,
                () -> stayService.checkIn(2, 1, 1, checkOut.plusDays(1).atTime(10, 0)));

        // Last valid day (checkOutDate - 1) -> allowed
        Stay validLateStay = stayService.checkIn(2, 1, 1, checkOut.minusDays(1).atTime(18, 0));
        assertNotNull(validLateStay);
    }

    @Test
    @DisplayName("Rejects check-in for non-CONFIRMED bookings (PENDING, CANCELLED, COMPLETED)")
    void testCheckIn_InvalidBookingStatus() {
        LocalDate today = LocalDate.now();
        Booking pending = createConfirmedBooking(3, today, today.plusDays(2));
        pending.setBookingStatus(BookingStatus.PENDING);

        Booking cancelled = createConfirmedBooking(4, today, today.plusDays(2));
        cancelled.setBookingStatus(BookingStatus.CANCELLED);

        Booking completed = createConfirmedBooking(5, today, today.plusDays(2));
        completed.setBookingStatus(BookingStatus.COMPLETED);

        assertThrows(IllegalStateException.class, () -> stayService.checkIn(3, 1, 1));
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(4, 1, 1));
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(5, 1, 1));
    }

    @Test
    @DisplayName("Validates Guest and Room belong to the same Booking via existing relationships and allows shared room")
    void testCheckIn_SameBookingMembershipAndSharedRoom() {
        LocalDate today = LocalDate.now();
        createConfirmedBooking(6, today, today.plusDays(2));

        // Guest not in Booking
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(6, 1, outsiderGuest.getGuestId()));

        // Room not in Booking
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(6, outsiderRoom.getRoomId(), 1));

        // Multiple guests belonging to same Booking can share Room 1
        Stay s1 = stayService.checkIn(6, 1, guest1.getGuestId());
        Stay s2 = stayService.checkIn(6, 1, guest2.getGuestId());
        assertNotEquals(s1.getStayId(), s2.getStayId());
        assertEquals(2, stayService.getStaysByBookingId(6).size());
        assertEquals(RoomStatus.AVAILABLE, room1.getRoomStatus());
    }

    @Test
    @DisplayName("Prevents duplicate active Stay for same Booking, Room, and Guest")
    void testCheckIn_PreventsDuplicateActiveStay() {
        LocalDate today = LocalDate.now();
        createConfirmedBooking(7, today, today.plusDays(2));

        stayService.checkIn(7, 1, 1);
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(7, 1, 1));
    }

    @Test
    @DisplayName("Prevents active room conflict across different Bookings")
    void testCheckIn_RejectsRoomOccupiedByDifferentBooking() {
        LocalDate today = LocalDate.now();
        createConfirmedBooking(8, today, today.plusDays(2));

        Booking secondBooking = new Booking();
        secondBooking.setBookingId(9);
        secondBooking.setBookingReference("REF-9");
        secondBooking.setCheckInDate(today);
        secondBooking.setCheckOutDate(today.plusDays(2));
        secondBooking.setBookingStatus(BookingStatus.CONFIRMED);
        secondBooking.getBookingRooms().add(new BookingRoom(secondBooking, room1, room1.getPrice()));
        secondBooking.getBookingGuests().add(new BookingGuest(secondBooking, outsiderGuest, "PRIMARY"));
        bookingDAO.save(secondBooking);

        stayService.checkIn(8, 1, 1);
        assertThrows(IllegalStateException.class, () -> stayService.checkIn(9, 1, outsiderGuest.getGuestId()));
    }

    @Test
    @DisplayName("Non-final checkOut returns null and keeps RoomStatus unchanged; final checkOut generates single Invoice")
    void testCheckOut_MultiStayFinalCheckoutAndRoomStatusIndependence() {
        LocalDate today = LocalDate.now();
        Booking booking = createConfirmedBooking(10, today, today.plusDays(2));
        booking.getBookingRooms().add(new BookingRoom(booking, room2, room2.getPrice()));

        Stay stay1 = stayService.checkIn(10, room1.getRoomId(), guest1.getGuestId(), today.atTime(14, 0));
        Stay stay2 = stayService.checkIn(10, room2.getRoomId(), guest2.getGuestId(), today.atTime(15, 0));

        // First checkout: still active stay2 -> NO invoice yet, null returned
        Invoice firstResult = stayService.checkOut(stay1.getStayId(), today.plusDays(1).atTime(10, 0));
        assertNull(firstResult);
        assertNull(invoiceDAO.findByBookingId(10));
        assertFalse(stayService.isBookingFinalCheckedOut(10));
        assertEquals(RoomStatus.AVAILABLE, room1.getRoomStatus());
        assertEquals(RoomStatus.MAINTENANCE, room2.getRoomStatus());

        // Second & final checkout: generates single Invoice atomically
        Invoice finalInvoice = stayService.checkOut(stay2.getStayId(), today.plusDays(2).atTime(11, 0));
        assertNotNull(finalInvoice);
        assertTrue(stayService.isBookingFinalCheckedOut(10));
        assertEquals(new BigDecimal("640.00"), finalInvoice.getRoomCharges()); // (120+200) * 2 nights
        assertEquals(PaymentStatus.PENDING, finalInvoice.getStatus());
        assertEquals(RoomStatus.AVAILABLE, room1.getRoomStatus());
        assertEquals(RoomStatus.MAINTENANCE, room2.getRoomStatus());

        // Cannot create new Stay once Invoice has been issued
        assertThrows(IllegalStateException.class,
                () -> stayService.checkIn(10, room1.getRoomId(), guest1.getGuestId(), today.atTime(16, 0)));
    }

    @Test
    @DisplayName("Duplicate checkout and checkout before check-in time are rejected")
    void testCheckOut_DuplicateAndInvalidSequenceRejected() {
        LocalDate today = LocalDate.now();
        createConfirmedBooking(11, today, today.plusDays(2));
        LocalDateTime checkInTime = today.atTime(14, 0);
        Stay stay = stayService.checkIn(11, 1, 1, checkInTime);

        // Before check-in time
        assertThrows(IllegalArgumentException.class,
                () -> stayService.checkOut(stay.getStayId(), checkInTime.minusMinutes(1)));

        // Valid checkout
        Invoice issued = stayService.checkOut(stay.getStayId(), checkInTime.plusHours(5));
        assertNotNull(issued);

        // Duplicate checkout
        assertThrows(IllegalStateException.class,
                () -> stayService.checkOut(stay.getStayId(), checkInTime.plusHours(6)));
    }

    @Test
    @DisplayName("Final checkout rolls back Stay.actualCheckOut if atomic Invoice persistence fails")
    void testCheckOut_AtomicRollbackOnFailure() {
        LocalDate today = LocalDate.now();
        createConfirmedBooking(12, today, today.plusDays(2));
        LocalDateTime checkInTime = today.atTime(14, 0);
        Stay stay = stayService.checkIn(12, 1, 1, checkInTime);

        invoiceDAO.setFailNextWrite(true);

        assertThrows(RuntimeException.class,
                () -> stayService.checkOut(stay.getStayId(), checkInTime.plusHours(10)));

        Stay persistedStay = stayDAO.findById(stay.getStayId());
        assertNull(persistedStay.getActualCheckOut(), "Stay checkout must roll back if Invoice persistence fails");
        assertTrue(persistedStay.isActive());
        assertNull(invoiceDAO.findByBookingId(12));
    }

    @Test
    @DisplayName("Stay does not contain removed calculateFinalAmount() and stays are permanent")
    void testStay_PermanentAndNoFinancialCalc() {
        boolean hasCalcFinalAmount = Arrays.stream(Stay.class.getMethods())
                .anyMatch(m -> m.getName().equals("calculateFinalAmount"));
        assertFalse(hasCalcFinalAmount, "Stay.calculateFinalAmount() must be removed");

        assertEquals(com.hotel.Idao.IGenericDAO.class, com.hotel.Idao.IStayDAO.class.getInterfaces()[0]);
        assertEquals(com.hotel.dao.GenericDAO.class, com.hotel.dao.StayDAO.class.getSuperclass());
        assertFalse(Arrays.stream(com.hotel.dao.StayDAO.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("deleteById")));

        boolean hasDelete = Arrays.stream(StayService.class.getMethods())
                .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                        || m.getName().toLowerCase().contains("remove"));
        assertFalse(hasDelete, "StayService must never expose delete methods");
    }

    @Test
    @DisplayName("Validates input bounds and query lookups")
    void testStay_ValidationAndQueries() {
        assertThrows(IllegalArgumentException.class, () -> stayService.checkIn(0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> stayService.checkIn(1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> stayService.checkIn(1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> stayService.checkIn(999, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> stayService.checkOut(0));
        assertThrows(IllegalArgumentException.class, () -> stayService.checkOut(999));
        assertThrows(IllegalArgumentException.class, () -> stayService.getStayById(0));
        assertThrows(IllegalArgumentException.class, () -> stayService.getStaysByBookingId(0));
        assertThrows(IllegalArgumentException.class, () -> stayService.getStaysByRoomId(0));
        assertThrows(IllegalArgumentException.class, () -> stayService.getStaysByGuestId(0));
        assertThrows(IllegalArgumentException.class, () -> stayService.isBookingFinalCheckedOut(0));
    }

    private static class InMemoryBookingDAO implements IBookingDAO {
        private final Map<Integer, Booking> db = new HashMap<>();

        @Override
        public void save(Booking entity) { db.put(entity.getBookingId(), entity); }
        @Override
        public Booking findById(int id) { return db.get(id); }
        @Override
        public List<Booking> findAll() { return new ArrayList<>(db.values()); }
        @Override
        public Booking update(Booking entity) { db.put(entity.getBookingId(), entity); return entity; }
        @Override
        public void deleteById(int id) { db.remove(id); }
        @Override
        public boolean existsOverlap(int r, LocalDate ci, LocalDate co, int ex) { return false; }
        @Override
        public boolean hasActiveOrFutureBookings(int r, LocalDate f) { return false; }
        @Override
        public boolean hasBookingHistory(int r) { return false; }
        @Override
        public boolean hasPackageBookingHistory(int p) { return false; }
        @Override
        public boolean hasServiceBookingHistory(int s) { return false; }
        @Override
        public boolean existsByBookingReference(String ref, int ex) { return false; }
    }

    private static class InMemoryRoomDAO implements IGenericDAO<Room> {
        private final Map<Integer, Room> db = new HashMap<>();

        @Override
        public void save(Room entity) { db.put(entity.getRoomId(), entity); }
        @Override
        public Room findById(int id) { return db.get(id); }
        @Override
        public List<Room> findAll() { return new ArrayList<>(db.values()); }
        @Override
        public Room update(Room entity) { db.put(entity.getRoomId(), entity); return entity; }
        @Override
        public void deleteById(int id) { db.remove(id); }
    }

    private static class InMemoryGuestDAO implements IGuestDAO {
        private final Map<Integer, Guest> db = new HashMap<>();

        @Override
        public void save(Guest entity) { db.put(entity.getGuestId(), entity); }
        @Override
        public Guest findById(int id) { return db.get(id); }
        @Override
        public List<Guest> findAll() { return new ArrayList<>(db.values()); }
        @Override
        public Guest update(Guest entity) { db.put(entity.getGuestId(), entity); return entity; }
        @Override
        public void deleteById(int id) { db.remove(id); }
        @Override
        public Guest findByNationalId(String nationalId) { return null; }
        @Override
        public Guest findByEmail(String email) { return null; }
        @Override
        public Guest findByPhone(String phone) { return null; }
        @Override
        public boolean hasBookingHistory(int guestId) { return false; }
        @Override
        public boolean existsByNationalId(String n, int ex) { return false; }
        @Override
        public boolean existsByEmail(String e, int ex) { return false; }
        @Override
        public boolean existsByPhone(String p, int ex) { return false; }
    }
}
