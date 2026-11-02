package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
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
    private BookingService bookingService;
    private Room singleRoom;
    private Room doubleRoom;

    @BeforeEach
    void setUp() {
        fakeDAO = new FakeBookingDAO();
        bookingService = new BookingService(fakeDAO);

        singleRoom = new Room("R101", 1, BigDecimal.valueOf(100.00), RoomStatus.AVAILABLE);
        singleRoom.setRoomId(101);

        doubleRoom = new Room("R102", 2, BigDecimal.valueOf(200.00), RoomStatus.AVAILABLE);
        doubleRoom.setRoomId(102);
    }

    private Booking createValidBooking() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-UNIT-001");
        booking.setCheckInDate(LocalDate.now().plusDays(2));
        booking.setCheckOutDate(LocalDate.now().plusDays(5)); // 3 nights
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        BookingRoom br = new BookingRoom(singleRoom, singleRoom.getPrice());
        booking.getBookingRooms().add(br);
        return booking;
    }

    @Test
    @DisplayName("calculateTotal: 3 nights x 100 room rate = 300.00")
    void testCalculateTotalRoomsOnly() {
        Booking booking = createValidBooking();
        BigDecimal total = bookingService.calculateTotal(booking);
        assertEquals(new BigDecimal("300.00"), total);
    }

    @Test
    @DisplayName("calculateTotal: rooms + package + service with quantity")
    void testCalculateTotalWithPackageAndService() {
        Booking booking = createValidBooking(); // 3 nights x 100 = 300

        Package pkg = new Package("Breakfast", "Buffet", BigDecimal.valueOf(50.00));
        BookingPackage bp = new BookingPackage();
        bp.setBooking(booking);
        bp.setPackageEntity(pkg);
        bp.setPackagePrice(pkg.getPrice());
        booking.getBookingPackages().add(bp);

        Service srv = new Service("Spa", "Massage", BigDecimal.valueOf(80.00));
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService();
        bs.setBooking(booking);
        bs.setService(srv);
        bs.setQuantity(2);
        bs.setUnitPrice(srv.getPrice()); // 2 x 80 = 160
        booking.getBookingServices().add(bs);

        BigDecimal total = bookingService.calculateTotal(booking);
        // 300 + 50 + 160 = 510.00
        assertEquals(new BigDecimal("510.00"), total);
    }

    @Test
    @DisplayName("Validation: check-in in the past should throw IllegalArgumentException")
    void testValidationPastCheckInThrows() {
        Booking booking = createValidBooking();
        booking.setCheckInDate(LocalDate.now().minusDays(2));
        booking.setCheckOutDate(LocalDate.now().plusDays(1));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("past"));
    }

    @Test
    @DisplayName("Validation: check-out before or equal to check-in should throw IllegalArgumentException")
    void testValidationCheckOutBeforeCheckIn() {
        Booking booking = createValidBooking();
        booking.setCheckOutDate(booking.getCheckInDate());

        assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
    }

    @Test
    @DisplayName("Validation: guests exceeding room capacity should throw IllegalArgumentException")
    void testValidationGuestsExceedCapacity() {
        Booking booking = createValidBooking(); // singleRoom capacity = 1
        booking.setNumberOfGuests(3);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("capacity"));
    }

    @Test
    @DisplayName("Validation: duplicate rooms in booking should throw IllegalArgumentException")
    void testValidationDuplicateRoomsInBooking() {
        Booking booking = createValidBooking();
        BookingRoom duplicateBr = new BookingRoom(singleRoom, singleRoom.getPrice());
        booking.getBookingRooms().add(duplicateBr);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                bookingService.createBooking(booking)
        );
        assertTrue(ex.getMessage().contains("Duplicate"));
    }

    @Test
    @DisplayName("Unsaved Booking: adding rooms, packages, services should not trigger DAO update when ID == 0")
    void testUnsavedBookingDoesNotCallDAOUpdate() {
        Booking unsaved = createValidBooking();
        unsaved.getBookingRooms().clear(); // start with empty

        bookingService.addRoom(unsaved, doubleRoom);
        assertEquals(1, unsaved.getBookingRooms().size());
        assertEquals(0, fakeDAO.updateCallCount, "DAO.update should NOT be called for unsaved booking");

        Package pkg = new Package("Dinner", "Buffet", BigDecimal.valueOf(40.00));
        bookingService.addPackage(unsaved, pkg);
        assertEquals(1, unsaved.getBookingPackages().size());
        assertEquals(0, fakeDAO.updateCallCount);

        Service srv = new Service("Laundry", "Wash", BigDecimal.valueOf(20.00));
        bookingService.addService(unsaved, srv, 1);
        assertEquals(1, unsaved.getBookingServices().size());
        assertEquals(0, fakeDAO.updateCallCount);

        // Now persist it cleanly
        bookingService.createBooking(unsaved);
        assertEquals(1, fakeDAO.saveCallCount);
    }

    @Test
    @DisplayName("Cancelled Booking: cannot be modified or re-cancelled")
    void testCancelledBookingCannotBeModified() {
        Booking booking = createValidBooking();
        booking.setBookingStatus(BookingStatus.CANCELLED);

        assertThrows(IllegalStateException.class, () ->
                bookingService.addRoom(booking, doubleRoom)
        );
        assertThrows(IllegalStateException.class, () ->
                bookingService.cancel(booking)
        );
        assertThrows(IllegalStateException.class, () ->
                bookingService.updateBooking(booking)
        );
    }

    @Test
    @DisplayName("Service Quantity: zero or negative quantity should throw IllegalArgumentException")
    void testServiceZeroOrNegativeQuantityThrows() {
        Booking booking = createValidBooking();
        Service srv = new Service("MiniBar", "Drinks", BigDecimal.valueOf(15.00));

        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(booking, srv, 0)
        );
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(booking, srv, -2)
        );
    }

    // In-memory fake DAO for Unit Testing without database dependencies
    private static class FakeBookingDAO implements IBookingDAO {
        int saveCallCount = 0;
        int updateCallCount = 0;
        private final List<Booking> store = new ArrayList<>();
        private int idSequence = 1000;

        @Override
        public void save(Booking entity) {
            saveCallCount++;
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
            return entity;
        }

        @Override
        public void deleteById(int id) {
            store.removeIf(b -> b.getBookingId() == id);
        }

        @Override
        public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
            return false;
        }
    }
}
