package com.hotel.service;

import com.hotel.dao.BookingDAO;
import com.hotel.dao.GenericDAO;
import com.hotel.dao.InvoiceDAO;
import com.hotel.dao.PaymentDAO;
import com.hotel.dao.StayDAO;
import com.hotel.model.*;
import com.hotel.model.Package;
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
class BookingServiceIntegrationTest {

    private static BookingService bookingService;
    private static BookingDAO bookingDAO;
    private static GenericDAO<Room> roomDAO;
    private static GenericDAO<Package> packageDAO;
    private static GenericDAO<Service> serviceDAO;
    private static GenericDAO<Guest> guestDAO;

    private static Room room1;
    private static Room room2;
    private static Room room3;
    private static Package testPackage;
    private static Service testService;
    private static Guest testGuest1;
    private static Guest testGuest2;

    private static int createdTestBookingId = 0;
    private static final List<Integer> testBookingIdsToCleanup = new ArrayList<>();
    private static final List<Integer> testRoomIdsToCleanup = new ArrayList<>();

    @BeforeAll
    static void initDependencies() {
        bookingDAO = new BookingDAO();
        roomDAO = new GenericDAO<>(Room.class);
        packageDAO = new GenericDAO<>(Package.class);
        serviceDAO = new GenericDAO<>(Service.class);
        guestDAO = new GenericDAO<>(Guest.class);
        bookingService = new BookingService(bookingDAO, roomDAO, packageDAO, serviceDAO,
                new PaymentDAO(), new InvoiceDAO(), new StayDAO());

        // Create 3 dedicated test rooms with unique UUID-based room numbers so existing DB data is untouched
        String rNum1 = "BK-TEST-" + UUID.randomUUID().toString().substring(0, 6);
        String rNum2 = "BK-TEST-" + UUID.randomUUID().toString().substring(0, 6);
        String rNum3 = "BK-TEST-" + UUID.randomUUID().toString().substring(0, 6);

        room1 = new Room(rNum1, 2, BigDecimal.valueOf(5000.00), RoomStatus.AVAILABLE);
        roomDAO.save(room1);
        testRoomIdsToCleanup.add(room1.getRoomId());

        room2 = new Room(rNum2, 3, BigDecimal.valueOf(6000.00), RoomStatus.AVAILABLE);
        roomDAO.save(room2);
        testRoomIdsToCleanup.add(room2.getRoomId());

        room3 = new Room(rNum3, 1, BigDecimal.valueOf(3000.00), RoomStatus.AVAILABLE);
        roomDAO.save(room3);
        testRoomIdsToCleanup.add(room3.getRoomId());

        // Create dedicated test Package, Service, Guest
        testPackage = new Package("Test All-Inclusive", "Full board package", BigDecimal.valueOf(250.00));
        packageDAO.save(testPackage);

        testService = new Service("Test Laundry Service", "Express wash", BigDecimal.valueOf(75.00));
        serviceDAO.save(testService);

        String gSuffix1 = UUID.randomUUID().toString().substring(0, 8);
        String gSuffix2 = UUID.randomUUID().toString().substring(0, 8);

        testGuest1 = new Guest("Test", "Guest1", "01000000001", "bk.guest1." + gSuffix1 + "@test.com", "NID-BK1-" + gSuffix1);
        guestDAO.save(testGuest1);

        testGuest2 = new Guest("Test", "Guest2", "01000000002", "bk.guest2." + gSuffix2 + "@test.com", "NID-BK2-" + gSuffix2);
        guestDAO.save(testGuest2);
    }

    @AfterAll
    static void cleanupTestData() {
        try {
            // 1. Delete test-created bookings first (cascades/cleans up BookingRoom, BookingPackage, BookingService, BookingGuest)
            for (Integer id : testBookingIdsToCleanup) {
                try {
                    Booking b = bookingDAO.findById(id);
                    if (b != null) {
                        bookingService.deleteBooking(id);
                    }
                } catch (Exception ignored) {
                }
            }

            // 2. Delete test-created Package
            if (testPackage != null && testPackage.getPackageId() > 0) {
                try {
                    packageDAO.deleteById(testPackage.getPackageId());
                } catch (Exception ignored) {}
            }

            // 3. Delete test-created Service
            if (testService != null && testService.getServiceId() > 0) {
                try {
                    serviceDAO.deleteById(testService.getServiceId());
                } catch (Exception ignored) {}
            }

            // 4. Delete test-created Guests
            if (testGuest1 != null && testGuest1.getId() > 0) {
                try {
                    guestDAO.deleteById(testGuest1.getId());
                } catch (Exception ignored) {}
            }

            if (testGuest2 != null && testGuest2.getId() > 0) {
                try {
                    guestDAO.deleteById(testGuest2.getId());
                } catch (Exception ignored) {}
            }

            // 5. Delete test-created Rooms (after all referencing bookings and booking-rooms are deleted)
            for (Integer roomId : testRoomIdsToCleanup) {
                try {
                    roomDAO.deleteById(roomId);
                } catch (Exception ignored) {}
            }
        } finally {
            JPAUtil.close();
        }
    }

    // ==========================================
    // Test 1: إنشاء Booking جديد وإضافة Room له ثم حفظه
    // ==========================================
    @Test
    @Order(1)
    @DisplayName("1. إنشاء Booking جديد وإضافة Room له ثم حفظه في SQL Server")
    void test1_CreateBookingWithRoom() {
        Booking booking = new Booking();
        String ref = "TEST-BK-" + UUID.randomUUID().toString().substring(0, 8);
        booking.setBookingReference(ref);
        booking.setCreatedDate(LocalDate.now());
        // Use future dates far away from existing Booking 2 (e.g., base date + offsets)
        LocalDate baseDate = LocalDate.now().plusMonths(6);
        booking.setCheckInDate(baseDate.plusDays(1));
        booking.setCheckOutDate(baseDate.plusDays(4)); // 3 nights
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);

        // Add Room 3 (capacity: 1, price: 3000.00)
        bookingService.addRoom(booking, room3);

        // Save booking
        bookingService.createBooking(booking);

        assertTrue(booking.getBookingId() > 0, "Booking ID should be generated by SQL Server IDENTITY");
        createdTestBookingId = booking.getBookingId();
        testBookingIdsToCleanup.add(createdTestBookingId);

        // 3 nights * 3000 = 9000.00
        assertEquals(new BigDecimal("9000.00"), booking.getTotalAmount());
    }

    // ==========================================
    // Test 2: استرجاع Booking باستخدام ID
    // ==========================================
    @Test
    @Order(2)
    @DisplayName("2. استرجاع Booking باستخدام ID والتحقق من صحة بياناته")
    void test2_GetBookingById() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        assertNotNull(fetched, "Booking should be found in database");
        assertEquals(createdTestBookingId, fetched.getBookingId());
        assertEquals(1, fetched.getBookingRooms().size());
        assertEquals(room3.getRoomId(), fetched.getBookingRooms().get(0).getRoom().getRoomId());
        assertEquals(BookingStatus.PENDING, fetched.getBookingStatus());
    }

    // ==========================================
    // Test 3: استرجاع كل الحجوزات
    // ==========================================
    @Test
    @Order(3)
    @DisplayName("3. استرجاع كل الحجوزات والتأكد أن القائمة تحتوي الحجز المنشأ")
    void test3_GetAllBookings() {
        List<Booking> all = bookingService.getAllBookings();
        assertNotNull(all);
        assertTrue(all.size() >= 1, "There should be at least 1 booking in database");
        boolean containsCreated = all.stream().anyMatch(b -> b.getBookingId() == createdTestBookingId);
        assertTrue(containsCreated, "List should contain the newly created test booking");
    }

    // ==========================================
    // Test 4: حساب إجمالي الحجز والتأكد من صحة الناتج
    // ==========================================
    @Test
    @Order(4)
    @DisplayName("4. حساب إجمالي الحجز والتأكد من دقة العملية الحسابية")
    void test4_CalculateTotal() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        BigDecimal calculated = bookingService.calculateTotal(fetched);
        assertEquals(new BigDecimal("9000.00"), calculated);
        assertEquals(0, calculated.compareTo(fetched.getTotalAmount()));
    }

    // ==========================================
    // Test 5: إضافة Room أخرى للحجز
    // ==========================================
    @Test
    @Order(5)
    @DisplayName("5. إضافة Room أخرى للحجز وتحديث الإجمالي تلقائياً")
    void test5_AddAnotherRoom() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        // Add Room 1 (price 5000.00, 3 nights = 15000.00)
        bookingService.addRoom(fetched, room1);

        Booking updated = bookingService.getBookingById(createdTestBookingId);
        assertEquals(2, updated.getBookingRooms().size());
        // 9000 (Room 3) + 15000 (Room 1) = 24000.00
        assertEquals(new BigDecimal("24000.00"), updated.getTotalAmount());
    }

    // ==========================================
    // Test 6: محاولة إضافة نفس الغرفة مرتين
    // ==========================================
    @Test
    @Order(6)
    @DisplayName("6. محاولة إضافة نفس الغرفة مرتين للحجز والتأكد من رمي استثناء")
    void test6_AddDuplicateRoomThrows() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        // Room 1 is already in fetched booking
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                bookingService.addRoom(fetched, room1)
        );
        assertTrue(ex.getMessage().contains("already added"));
    }

    // ==========================================
    // Test 7: محاولة حجز غرفة في فترة متداخلة مع حجز موجود
    // ==========================================
    @Test
    @Order(7)
    @DisplayName("7. محاولة حجز غرفة في فترة متداخلة مع حجز موجود ومنع التداخل")
    void test7_ConflictBookingOverlapThrows() {
        // We know test booking created in test 1 & 5 reserves Room 1 from baseDate+1 to baseDate+4
        // Attempt to create a new booking for Room 1 overlapping with baseDate+2 to baseDate+5
        LocalDate baseDate = LocalDate.now().plusMonths(6);
        Booking overlapping = new Booking();
        overlapping.setBookingReference("TEST-OVERLAP-" + UUID.randomUUID().toString().substring(0, 8));
        overlapping.setCheckInDate(baseDate.plusDays(2));
        overlapping.setCheckOutDate(baseDate.plusDays(5));
        overlapping.setNumberOfGuests(1);
        overlapping.setBookingStatus(BookingStatus.PENDING);

        BookingRoom br = new BookingRoom(room1, room1.getPrice());
        overlapping.getBookingRooms().add(br);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                bookingService.createBooking(overlapping)
        );
        assertTrue(ex.getMessage().contains("already booked"));
    }

    // ==========================================
    // Test 8: إضافة Package
    // ==========================================
    @Test
    @Order(8)
    @DisplayName("8. إضافة Package للحجز والتحقق من حفظها وزيادة الإجمالي")
    void test8_AddPackage() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        BigDecimal amountBefore = fetched.getTotalAmount();

        bookingService.addPackage(fetched, testPackage);

        Booking updated = bookingService.getBookingById(createdTestBookingId);
        assertEquals(1, updated.getBookingPackages().size());
        BookingPackage bp = updated.getBookingPackages().get(0);
        assertEquals(testPackage.getPackageId(), bp.getPackageEntity().getPackageId());
        // Verify UML methods
        assertEquals(new BigDecimal("250.00"), bp.calculatePackageCost());
        assertEquals(testPackage.getPackageId(), bp.getPackageDetails().getPackageId());
        assertNotNull(bp.getBookingDetails());
        // Total should increase by testPackage price (250.00)
        assertEquals(amountBefore.add(testPackage.getPrice()), updated.getTotalAmount());
    }

    // ==========================================
    // Test 9: إضافة Service بكمية صحيحة وتجربة كمية صفر أو سالبة
    // ==========================================
    @Test
    @Order(9)
    @DisplayName("9. إضافة Service بكمية صحيحة وتجربة كمية صفر أو سالبة")
    void test9_AddServiceValidAndInvalid() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);

        // Negative quantity should throw
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(fetched, testService, -1)
        );

        // Zero quantity should throw
        assertThrows(IllegalArgumentException.class, () ->
                bookingService.addService(fetched, testService, 0)
        );

        // Valid quantity = 2 (2 x 75.00 = 150.00)
        BigDecimal amountBefore = fetched.getTotalAmount();
        bookingService.addService(fetched, testService, 2);

        Booking updated = bookingService.getBookingById(createdTestBookingId);
        assertEquals(1, updated.getBookingServices().size());
        com.hotel.model.BookingService bs = updated.getBookingServices().get(0);
        assertEquals(2, bs.getQuantity());
        // Verify UML methods
        assertEquals(new BigDecimal("150.00"), bs.calculateSubtotal());
        assertEquals(testService.getServiceId(), bs.getServiceDetails().getServiceId());
        assertNotNull(bs.getBookingDetails());
        assertEquals(amountBefore.add(BigDecimal.valueOf(150.00)), updated.getTotalAmount());
    }

    // ==========================================
    // Test 10: إضافة Guest واختبار سعة الغرف
    // ==========================================
    @Test
    @Order(10)
    @DisplayName("10. إضافة Guest واختبار سعة الغرف وعدد النزلاء")
    void test10_AddGuestAndCapacity() {
        // Create dedicated test booking with a single room (capacity: 1)
        Booking booking = new Booking();
        booking.setBookingReference("TEST-CAP-" + UUID.randomUUID().toString().substring(0, 8));
        LocalDate baseDate = LocalDate.now().plusMonths(7);
        booking.setCheckInDate(baseDate.plusDays(10));
        booking.setCheckOutDate(baseDate.plusDays(12));
        booking.setNumberOfGuests(1);
        booking.setBookingStatus(BookingStatus.PENDING);
        bookingService.addRoom(booking, room3); // room3 capacity = 1
        bookingService.createBooking(booking);
        testBookingIdsToCleanup.add(booking.getBookingId());

        // First guest: should succeed
        bookingService.addGuest(booking, testGuest1);
        assertEquals(1, booking.getBookingGuests().size());
        BookingGuest bg = booking.getBookingGuests().get(0);
        assertEquals(testGuest1.getId(), bg.getGuestDetails().getId());
        assertNotNull(bg.getBookingDetails());
        assertEquals("GUEST", bg.getGuestRole());

        // Second guest: capacity is 1, so this MUST throw IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                bookingService.addGuest(booking, testGuest2)
        );
        assertTrue(ex.getMessage().contains("exceed"));
    }

    // ==========================================
    // Test 11: تأكيد Booking حالته PENDING
    // ==========================================
    @Test
    @Order(11)
    @DisplayName("11. تأكيد Booking حالته PENDING وتحديث حالته إلى CONFIRMED")
    void test11_ConfirmBooking() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        assertEquals(BookingStatus.PENDING, fetched.getBookingStatus());

        bookingService.confirm(fetched);

        Booking updated = bookingService.getBookingById(createdTestBookingId);
        assertEquals(BookingStatus.CONFIRMED, updated.getBookingStatus());

        // Confirming again should throw
        assertThrows(IllegalStateException.class, () ->
                bookingService.confirm(updated)
        );
    }

    // ==========================================
    // Test 12: إلغاء Booking
    // ==========================================
    @Test
    @Order(12)
    @DisplayName("12. إلغاء Booking وتحديث حالته إلى CANCELLED واسترجاع المبلغ")
    void test12_CancelBooking() {
        Booking fetched = bookingService.getBookingById(createdTestBookingId);
        BigDecimal expectedAmount = fetched.getTotalAmount();

        BigDecimal refunded = bookingService.cancel(fetched);
        assertEquals(expectedAmount, refunded);

        Booking updated = bookingService.getBookingById(createdTestBookingId);
        assertEquals(BookingStatus.CANCELLED, updated.getBookingStatus());

        // Cancelling an already cancelled booking should throw
        assertThrows(IllegalStateException.class, () ->
                bookingService.cancel(updated)
        );
    }

    // ==========================================
    // Test 13: محاولة تعديل Booking ملغي
    // ==========================================
    @Test
    @Order(13)
    @DisplayName("13. محاولة تعديل Booking ملغي والتأكد من رفض أي تعديلات")
    void test13_ModifyCancelledBookingThrows() {
        Booking cancelled = bookingService.getBookingById(createdTestBookingId);
        assertEquals(BookingStatus.CANCELLED, cancelled.getBookingStatus());

        assertThrows(IllegalStateException.class, () ->
                bookingService.addRoom(cancelled, room2)
        );

        assertThrows(IllegalStateException.class, () ->
                bookingService.addPackage(cancelled, testPackage)
        );

        assertThrows(IllegalStateException.class, () ->
                bookingService.addService(cancelled, testService, 1)
        );

        assertThrows(IllegalStateException.class, () ->
                bookingService.updateBooking(cancelled)
        );
    }

    // ==========================================
    // Test 14: اختبار Update و Delete
    // ==========================================
    @Test
    @Order(14)
    @DisplayName("14. اختبار Update و Delete على Booking والتأكد من الحذف التتابعي")
    void test14_UpdateAndDeleteBooking() {
        // Create a new fresh booking for Update and Delete test
        Booking b = new Booking();
        b.setBookingReference("TEST-UPD-DEL-" + UUID.randomUUID().toString().substring(0, 8));
        LocalDate baseDate = LocalDate.now().plusMonths(8);
        LocalDate checkIn = baseDate.plusDays(1);
        LocalDate checkOut2Nights = baseDate.plusDays(3);
        LocalDate checkOut3Nights = baseDate.plusDays(4);

        b.setCheckInDate(checkIn);
        b.setCheckOutDate(checkOut2Nights);
        b.setNumberOfGuests(1);
        b.setBookingStatus(BookingStatus.PENDING);
        bookingService.addRoom(b, room3);
        bookingService.createBooking(b);
        int targetId = b.getBookingId();
        testBookingIdsToCleanup.add(targetId);

        // 1. Test Update
        b.setNumberOfGuests(1);
        b.setCheckOutDate(checkOut3Nights); // extend to 3 nights
        bookingService.updateBooking(b);

        Booking updated = bookingService.getBookingById(targetId);
        assertEquals(checkOut3Nights, updated.getCheckOutDate());
        assertEquals(new BigDecimal("9000.00"), updated.getTotalAmount()); // 3 nights x 3000

        // 2. Test Delete
        bookingService.deleteBooking(targetId);

        Booking deleted = bookingService.getBookingById(targetId);
        assertNull(deleted, "Booking should no longer exist in database after deletion");
    }
}
