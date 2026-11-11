package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.*;
import com.hotel.model.Package;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.PaymentMethod;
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

class InvoiceServiceUnitTest {

    private FakeInvoiceDAO invoiceDAO;
    private InMemoryBookingDAO bookingDAO;
    private FakeStayDAO stayDAO;
    private FakePaymentDAO paymentDAO;
    private FakeRefundDAO refundDAO;
    private InvoiceService invoiceService;

    private Room room1;
    private Room room2;
    private Guest guest1;

    @BeforeEach
    void setUp() {
        invoiceDAO = new FakeInvoiceDAO();
        bookingDAO = new InMemoryBookingDAO();
        stayDAO = new FakeStayDAO(invoiceDAO);
        paymentDAO = new FakePaymentDAO(invoiceDAO);
        refundDAO = new FakeRefundDAO(paymentDAO, invoiceDAO);
        invoiceService = new InvoiceService(invoiceDAO, bookingDAO, stayDAO, paymentDAO, refundDAO);

        room1 = new Room("101", 2, new BigDecimal("100.00"), RoomStatus.AVAILABLE);
        room1.setRoomId(1);
        room2 = new Room("102", 2, new BigDecimal("150.00"), RoomStatus.AVAILABLE);
        room2.setRoomId(2);

        guest1 = new Guest("Alice", "Smith", "01012345678", "alice@example.com", "NID-100");
        guest1.setGuestId(10);
    }

    private Booking createBookingWithCharges(int id, LocalDate checkIn, LocalDate checkOut, BookingStatus status) {
        Booking booking = new Booking();
        booking.setBookingId(id);
        booking.setBookingReference("BK-" + id);
        booking.setCheckInDate(checkIn);
        booking.setCheckOutDate(checkOut);
        booking.setNumberOfGuests(2);
        booking.setBookingStatus(status);

        BookingRoom br = new BookingRoom(booking, room1, new BigDecimal("100.555"));
        booking.getBookingRooms().add(br);

        Package pkg = new Package("Breakfast", "Morning buffet", new BigDecimal("50.125"));
        pkg.setPackageId(1);
        BookingPackage bp = new BookingPackage(booking, pkg, pkg.getPrice());
        booking.getBookingPackages().add(bp);

        Service srv = new Service("Spa", "Massage", new BigDecimal("40.00"));
        srv.setServiceId(1);
        com.hotel.model.BookingService bs = new com.hotel.model.BookingService(
                booking, srv, 2, new BigDecimal("40.005"), checkIn.plusDays(1));
        booking.getBookingServices().add(bs);

        bookingDAO.save(booking);
        return booking;
    }

    private Stay createCheckedOutStay(Booking booking, Room room, Guest guest) {
        Stay stay = new Stay(booking, room, guest, booking.getCheckInDate().atTime(14, 0));
        stay.checkOut(booking.getCheckOutDate().atTime(11, 0));
        stayDAO.save(stay);
        return stay;
    }

    @Test
    @DisplayName("Generate invoice calculates room, package, service charges with HALF_UP rounding and defaults taxes/discounts to 0.00")
    void testGenerateInvoice_DefaultsAndRounding() {
        Booking booking = createBookingWithCharges(1, LocalDate.now().minusDays(2), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking, room1, guest1);

        Invoice invoice = invoiceService.generateInvoice(1);

        // roomCharges: 100.555 * 2 = 201.11
        // packageCharges: 50.125 -> 50.13
        // serviceCharges: 40.005 * 2 = 80.01
        // taxes: 0.00, discounts: 0.00 -> total: 331.25
        assertEquals(new BigDecimal("201.11"), invoice.getRoomCharges());
        assertEquals(new BigDecimal("50.13"), invoice.getPackageCharges());
        assertEquals(new BigDecimal("80.01"), invoice.getServiceCharges());
        assertEquals(new BigDecimal("0.00"), invoice.getTaxes());
        assertEquals(new BigDecimal("0.00"), invoice.getDiscounts());
        assertEquals(new BigDecimal("331.25"), invoice.getTotalAmount());
        assertEquals(new BigDecimal("0.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PENDING, invoice.getStatus());
        assertEquals(new BigDecimal("331.25"), invoice.calculateRemainingBalance());
        assertNotNull(invoice.getIssuedDate());
        assertTrue(invoice.isIssued());
    }

    @Test
    @DisplayName("Generate invoice applies explicit pre-issuance taxes and discounts with HALF_UP rounding")
    void testGenerateInvoice_ExplicitTaxesAndDiscounts() {
        Booking booking = new Booking();
        booking.setBookingId(2);
        booking.setBookingReference("BK-2");
        booking.setCheckInDate(LocalDate.now().minusDays(3));
        booking.setCheckOutDate(LocalDate.now());
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.getBookingRooms().add(new BookingRoom(booking, room1, new BigDecimal("100.00")));
        bookingDAO.save(booking);
        createCheckedOutStay(booking, room1, guest1);

        Invoice invoice = invoiceService.generateInvoice(2, new BigDecimal("30.005"), new BigDecimal("15.004"));

        // 300.00 + 30.01 - 15.00 = 315.01
        assertEquals(new BigDecimal("300.00"), invoice.getRoomCharges());
        assertEquals(new BigDecimal("30.01"), invoice.getTaxes());
        assertEquals(new BigDecimal("15.00"), invoice.getDiscounts());
        assertEquals(new BigDecimal("315.01"), invoice.getTotalAmount());
    }

    @Test
    @DisplayName("Rejects negative taxes, negative discounts, or discounts exceeding subtotal plus taxes")
    void testGenerateInvoice_InvalidTaxesAndDiscounts() {
        Booking booking = createBookingWithCharges(3, LocalDate.now().minusDays(1), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking, room1, guest1);

        assertThrows(IllegalArgumentException.class,
                () -> invoiceService.generateInvoice(3, new BigDecimal("-1.00"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> invoiceService.generateInvoice(3, BigDecimal.ZERO, new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class,
                () -> invoiceService.generateInvoice(3, BigDecimal.ZERO, new BigDecimal("9999.00")));
    }

    @Test
    @DisplayName("Rejects premature invoice issuance when no stays exist or an active stay remains")
    void testGenerateInvoice_NoPrematureIssuance() {
        Booking booking = createBookingWithCharges(4, LocalDate.now().minusDays(2), LocalDate.now(), BookingStatus.CONFIRMED);

        // No stays yet
        assertThrows(IllegalStateException.class, () -> invoiceService.generateInvoice(4));

        // Active stay exists
        Stay activeStay = new Stay(booking, room1, guest1, LocalDateTime.now().minusDays(1));
        stayDAO.save(activeStay);
        assertThrows(IllegalStateException.class, () -> invoiceService.generateInvoice(4));
        assertNull(invoiceDAO.findByBookingId(4));
    }

    @Test
    @DisplayName("Prevents duplicate invoice generation for the same booking")
    void testGenerateInvoice_PreventsDuplicate() {
        Booking booking = createBookingWithCharges(5, LocalDate.now().minusDays(2), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking, room1, guest1);

        invoiceService.generateInvoice(5);
        assertThrows(IllegalStateException.class, () -> invoiceService.generateInvoice(5));
        assertEquals(1, invoiceDAO.findAll().size());
    }

    @Test
    @DisplayName("Issued invoice original financial charge fields are immutable")
    void testInvoice_ImmutabilityAfterIssuance() {
        Booking booking = createBookingWithCharges(6, LocalDate.now().minusDays(2), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking, room1, guest1);

        Invoice invoice = invoiceService.generateInvoice(6);

        assertThrows(IllegalStateException.class, () -> invoice.setRoomCharges(new BigDecimal("999.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setPackageCharges(new BigDecimal("999.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setServiceCharges(new BigDecimal("999.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setTaxes(new BigDecimal("50.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setDiscounts(new BigDecimal("50.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setTotalAmount(new BigDecimal("100.00")));
        assertThrows(IllegalStateException.class, () -> invoice.setIssuedDate(LocalDateTime.now().plusDays(1)));
        assertThrows(IllegalStateException.class, () -> invoice.setBooking(booking));
        assertThrows(IllegalStateException.class, () -> invoice.generateInvoice(booking));
    }

    @Test
    @DisplayName("Pre-checkout settled payments initialize Invoice paidAmount and PaymentStatus accurately")
    void testGenerateInvoice_ReconcilesPreCheckoutPayments() {
        Booking booking = new Booking();
        booking.setBookingId(7);
        booking.setBookingReference("BK-7");
        booking.setCheckInDate(LocalDate.now().minusDays(2));
        booking.setCheckOutDate(LocalDate.now());
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.getBookingRooms().add(new BookingRoom(booking, room1, new BigDecimal("100.00")));
        bookingDAO.save(booking);
        createCheckedOutStay(booking, room1, guest1);

        Payment deposit = new Payment(booking, new BigDecimal("75.00"), PaymentMethod.CASH);
        paymentDAO.save(deposit);

        Invoice invoice = invoiceService.generateInvoice(7);
        assertEquals(new BigDecimal("200.00"), invoice.getTotalAmount());
        assertEquals(new BigDecimal("75.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.getStatus());
        assertEquals(new BigDecimal("125.00"), invoiceService.calculateRemainingBalance(invoice.getInvoiceId()));
    }

    @Test
    @DisplayName("Validates invalid inputs, non-existent booking/invoice, and rejects CANCELLED/PENDING bookings")
    void testInvoice_ValidationAndQueries() {
        assertThrows(IllegalArgumentException.class, () -> invoiceService.generateInvoice(0));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.generateInvoice(999));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.getInvoiceById(0));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.getInvoiceByBookingId(-1));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.calculateRemainingBalance(999));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.getInvoiceDetails(999));
        assertThrows(IllegalArgumentException.class, () -> invoiceService.getInvoicesByStatus(null));

        Booking cancelled = createBookingWithCharges(8, LocalDate.now().minusDays(1), LocalDate.now(), BookingStatus.CANCELLED);
        createCheckedOutStay(cancelled, room1, guest1);
        assertThrows(IllegalStateException.class, () -> invoiceService.generateInvoice(8));
    }

    @Test
    @DisplayName("Invoice records are permanent and InvoiceService exposes no delete or supplementary methods")
    void testInvoice_PermanentRetention() throws NoSuchMethodException {
        assertEquals(com.hotel.Idao.IGenericDAO.class, com.hotel.Idao.IInvoiceDAO.class.getInterfaces()[0]);
        assertEquals(com.hotel.dao.GenericDAO.class, com.hotel.dao.InvoiceDAO.class.getSuperclass());
        assertFalse(Arrays.stream(com.hotel.dao.InvoiceDAO.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("deleteById")));
        boolean hasDelete = Arrays.stream(InvoiceService.class.getMethods())
                .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                        || m.getName().toLowerCase().contains("remove"));
        assertFalse(hasDelete, "InvoiceService must never expose delete operations");
    }

    @Test
    @DisplayName("Invoice details formatter includes charges, balances, and settlement status")
    void testGetInvoiceDetails() {
        Booking booking = createBookingWithCharges(9, LocalDate.now().minusDays(1), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking, room1, guest1);
        Invoice invoice = invoiceService.generateInvoice(9);

        String details = invoiceService.getInvoiceDetails(invoice.getInvoiceId());
        assertTrue(details.contains("Booking #9"));
        assertTrue(details.contains("Status: PENDING"));
        assertTrue(details.contains("Total: " + invoice.getTotalAmount()));
    }

    @Test
    @DisplayName("F-14: Direct manipulation of Invoice paidAmount and status is rejected")
    void testInvoice_DirectFinancialStateManipulationRejected() {
        Booking booking9 = createBookingWithCharges(9, LocalDate.now().minusDays(2), LocalDate.now(), BookingStatus.CONFIRMED);
        createCheckedOutStay(booking9, room1, guest1);
        Invoice invoice = invoiceService.generateInvoice(booking9.getBookingId(), new BigDecimal("20.00"), new BigDecimal("10.00"));

        assertThrows(IllegalStateException.class,
                () -> invoice.setPaidAmount(new BigDecimal("100.00")),
                "Direct setPaidAmount must be rejected");
        assertThrows(IllegalStateException.class,
                () -> invoice.setStatus(PaymentStatus.PAID),
                "Direct setStatus must be rejected");

        // Controlled payment and refund settlement workflows remain functional
        invoice.applyPaymentAmount(new BigDecimal("200.00"));
        assertEquals(new BigDecimal("200.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.getStatus());

        invoice.applyCompletedRefundAmount(new BigDecimal("50.00"));
        assertEquals(new BigDecimal("150.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.getStatus());

        invoice.reconcileSettlement(invoice.getTotalAmount(), false);
        assertEquals(invoice.getTotalAmount(), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PAID, invoice.getStatus());
    }

    private static class InMemoryBookingDAO implements IBookingDAO {
        private final Map<Integer, Booking> db = new HashMap<>();

        @Override
        public void save(Booking entity) {
            db.put(entity.getBookingId(), entity);
        }

        @Override
        public Booking findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Booking> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Booking update(Booking entity) {
            db.put(entity.getBookingId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }

        @Override
        public boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId) {
            return false;
        }

        @Override
        public boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate) {
            return false;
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
            return false;
        }
    }
}
