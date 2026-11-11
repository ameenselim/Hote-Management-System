package com.hotel.service;

import com.hotel.dao.BookingDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.dao.InvoiceDAO;
import com.hotel.dao.PaymentDAO;
import com.hotel.dao.StayDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingRoom;
import com.hotel.model.Package;
import com.hotel.model.Room;
import com.hotel.model.Service;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.RoomStatus;
import com.hotel.util.JPAUtil;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BookingRoomIntegrationTest {

    private static BookingService bookingService;
    private static BookingDAO bookingDAO;
    private static GenericDAO<Room> roomDAO;
    private static GenericDAO<Package> packageDAO;
    private static GenericDAO<Service> serviceDAO;

    private static Room testRoom1;
    private static Room testRoom2;
    private static int createdBookingId = 0;
    private static final List<Integer> cleanupBookingIds = new ArrayList<>();
    private static final List<Integer> cleanupRoomIds = new ArrayList<>();

    @BeforeAll
    static void setUp() {
        bookingDAO = new BookingDAO();
        roomDAO = new GenericDAO<>(Room.class);
        packageDAO = new GenericDAO<>(Package.class);
        serviceDAO = new GenericDAO<>(Service.class);
        bookingService = new BookingService(bookingDAO, roomDAO, packageDAO, serviceDAO,
                new PaymentDAO(), new InvoiceDAO(), new StayDAO());

        // Create 2 dedicated test rooms with unique numbers so existing DB data is untouched
        String rNum1 = "BR-TEST-" + UUID.randomUUID().toString().substring(0, 5);
        String rNum2 = "BR-TEST-" + UUID.randomUUID().toString().substring(0, 5);

        testRoom1 = new Room(rNum1, 2, BigDecimal.valueOf(120.00), RoomStatus.AVAILABLE);
        roomDAO.save(testRoom1);
        cleanupRoomIds.add(testRoom1.getRoomId());

        testRoom2 = new Room(rNum2, 2, BigDecimal.valueOf(180.00), RoomStatus.AVAILABLE);
        roomDAO.save(testRoom2);
        cleanupRoomIds.add(testRoom2.getRoomId());
    }

    @AfterAll
    static void tearDown() {
        try {
            for (Integer bookingId : cleanupBookingIds) {
                try {
                    Booking b = bookingDAO.findById(bookingId);
                    if (b != null) {
                        bookingService.deleteBooking(bookingId);
                    }
                } catch (Exception ignored) {
                }
            }

            for (Integer roomId : cleanupRoomIds) {
                try {
                    roomDAO.deleteById(roomId);
                } catch (Exception ignored) {
                }
            }
        } finally {
            JPAUtil.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("Integration: BookingRoom.calculateRoomCost() with database-persisted entities")
    void testCalculateRoomCostWithPersistedEntities() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-BR-" + UUID.randomUUID().toString().substring(0, 6));
        LocalDate baseDate = LocalDate.now().plusMonths(6);
        booking.setCheckInDate(baseDate.plusDays(10));
        booking.setCheckOutDate(baseDate.plusDays(14)); // 4 nights

        BookingRoom br = new BookingRoom(booking, testRoom1, testRoom1.getPrice()); // 120.00
        BigDecimal cost = br.calculateRoomCost();

        // 4 nights x 120.00 = 480.00
        assertEquals(new BigDecimal("480.00"), cost);
        assertEquals(testRoom1.getRoomId(), br.getRoomDetails().getRoomId());
        assertEquals(booking, br.getBookingDetails());
    }

    @Test
    @Order(2)
    @DisplayName("Integration: Add multiple rooms, persist Booking to SQL Server, and verify total")
    void testAddRoomsAndPersist() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-INT-" + UUID.randomUUID().toString().substring(0, 8));
        LocalDate baseDate = LocalDate.now().plusMonths(6);
        booking.setCheckInDate(baseDate.plusDays(20));
        booking.setCheckOutDate(baseDate.plusDays(23)); // 3 nights
        booking.setNumberOfGuests(2);
        booking.setBookingStatus(BookingStatus.PENDING);

        // Add testRoom1 (120 x 3 = 360.00)
        bookingService.addRoom(booking, testRoom1);

        // Add testRoom2 (180 x 3 = 540.00)
        bookingService.addRoom(booking, testRoom2);

        // Save to DB
        bookingService.createBooking(booking);
        assertTrue(booking.getBookingId() > 0);
        createdBookingId = booking.getBookingId();
        cleanupBookingIds.add(createdBookingId);

        // 360 + 540 = 900.00
        assertEquals(new BigDecimal("900.00"), booking.getTotalAmount());

        Booking reloaded = bookingDAO.findById(createdBookingId);
        assertNotNull(reloaded);
        assertEquals(2, reloaded.getBookingRooms().size());
        assertEquals(new BigDecimal("900.00"), reloaded.getTotalAmount());
    }

    @Test
    @Order(3)
    @DisplayName("Integration: removeRoom() removes BookingRoom association, updates total in DB, but preserves actual Room")
    void testRemoveRoom_PreservesRoomEntityInDatabase() {
        Booking booking = bookingDAO.findById(createdBookingId);
        assertNotNull(booking);
        assertEquals(2, booking.getBookingRooms().size());

        // Remove testRoom1 (120.00) from the persisted booking
        bookingService.removeRoom(booking, testRoom1.getRoomId());

        // Reload booking from DB
        Booking updatedBooking = bookingDAO.findById(createdBookingId);
        assertNotNull(updatedBooking);
        assertEquals(1, updatedBooking.getBookingRooms().size());
        assertEquals(testRoom2.getRoomId(), updatedBooking.getBookingRooms().get(0).getRoom().getRoomId());

        // Total should now be only testRoom2 (180 x 3 = 540.00)
        assertEquals(new BigDecimal("540.00"), updatedBooking.getTotalAmount());

        // Verify that the actual testRoom1 STILL EXISTS in the database!
        Room roomStillInDB = roomDAO.findById(testRoom1.getRoomId());
        assertNotNull(roomStillInDB, "The actual Room entity must NEVER be deleted when removed from a booking!");
        assertEquals(testRoom1.getRoomNumber(), roomStillInDB.getRoomNumber());
    }

    @Test
    @Order(4)
    @DisplayName("Integration: removeRoom() 3-day restriction on persisted booking")
    void testRemoveRoom_3DayRestriction() {
        Booking booking = new Booking();
        booking.setBookingReference("REF-3DAY-" + UUID.randomUUID().toString().substring(0, 8));
        // Check-in is 2 days from today
        booking.setCheckInDate(LocalDate.now().plusDays(2));
        booking.setCheckOutDate(LocalDate.now().plusDays(5));
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        bookingService.addRoom(booking, testRoom1);
        bookingService.addRoom(booking, testRoom2);

        // Must reject removal because check-in is <= 3 days away
        assertThrows(IllegalStateException.class, () ->
                bookingService.removeRoom(booking, testRoom1.getRoomId())
        );
    }
}

