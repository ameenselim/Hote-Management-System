package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.*;
import com.hotel.model.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PaymentServiceUnitTest {

    private FakeInvoiceDAO invoiceDAO;
    private FakePaymentDAO paymentDAO;
    private FakeRefundDAO refundDAO;
    private InMemoryBookingDAO bookingDAO;
    private PaymentService paymentService;

    private Room room;

    @BeforeEach
    void setUp() {
        invoiceDAO = new FakeInvoiceDAO();
        paymentDAO = new FakePaymentDAO(invoiceDAO);
        refundDAO = new FakeRefundDAO(paymentDAO, invoiceDAO);
        bookingDAO = new InMemoryBookingDAO();
        paymentService = new PaymentService(paymentDAO, bookingDAO, invoiceDAO, refundDAO);

        room = new Room("101", 2, new BigDecimal("100.00"), RoomStatus.AVAILABLE);
        room.setRoomId(1);
    }

    private Booking createBookingAndInvoice(int bookingId, String roomRate, int nights) {
        Booking booking = new Booking();
        booking.setBookingId(bookingId);
        booking.setBookingReference("PAY-BK-" + bookingId);
        booking.setCheckInDate(LocalDate.now().minusDays(nights));
        booking.setCheckOutDate(LocalDate.now());
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.getBookingRooms().add(new BookingRoom(booking, room, new BigDecimal(roomRate)));
        booking.setTotalAmount(new BigDecimal(roomRate).multiply(BigDecimal.valueOf(nights)));
        bookingDAO.save(booking);

        Invoice invoice = new Invoice();
        invoice.generateInvoice(booking);
        invoiceDAO.save(invoice);
        return booking;
    }

    @Test
    @DisplayName("Cash payment settles immediately to PAID and updates Invoice paidAmount and settlement status")
    void testRecordPayment_CashImmediateSettlement() {
        createBookingAndInvoice(1, "150.00", 2); // 300.00 total

        Payment p1 = paymentService.recordPayment(1, new BigDecimal("100.00"), PaymentMethod.CASH);
        assertEquals(PaymentTransactionStatus.PAID, p1.getStatus());

        Invoice inv = invoiceDAO.findByBookingId(1);
        assertEquals(new BigDecimal("100.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, inv.getStatus());
        assertEquals(new BigDecimal("200.00"), inv.calculateRemainingBalance());

        Payment p2 = paymentService.recordPayment(1, new BigDecimal("200.00"), PaymentMethod.CASH);
        assertEquals(PaymentTransactionStatus.PAID, p2.getStatus());

        assertEquals(new BigDecimal("300.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PAID, inv.getStatus());
        assertEquals(new BigDecimal("0.00"), inv.calculateRemainingBalance());
    }

    @Test
    @DisplayName("Credit/Debit card payments stay PENDING and do not update Invoice until explicit confirmation")
    void testRecordPayment_CardPendingAndConfirmationLifecycle() {
        createBookingAndInvoice(2, "100.00", 2); // 200.00 total

        Payment card1 = paymentService.recordPayment(2, new BigDecimal("80.00"), PaymentMethod.CREDIT_CARD, "TXN-1001");
        assertEquals(PaymentTransactionStatus.PENDING, card1.getStatus());

        Invoice inv = invoiceDAO.findByBookingId(2);
        assertEquals(new BigDecimal("0.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PENDING, inv.getStatus());

        // External confirmation fails -> FAILED, Invoice untouched
        Payment failedCard = paymentService.confirmCardPayment(card1.getPaymentId(), false);
        assertEquals(PaymentTransactionStatus.FAILED, failedCard.getStatus());
        assertEquals(new BigDecimal("0.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PENDING, inv.getStatus());

        // Another debit card payment -> confirm succeeds -> PAID, Invoice updated
        Payment debit = paymentService.recordPayment(2, new BigDecimal("200.00"), PaymentMethod.DEBIT_CARD, "TXN-1002");
        assertEquals(PaymentTransactionStatus.PENDING, debit.getStatus());

        Payment confirmed = paymentService.confirmCardPayment(debit.getPaymentId(), true);
        assertEquals(PaymentTransactionStatus.PAID, confirmed.getStatus());
        assertEquals(new BigDecimal("200.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PAID, inv.getStatus());
    }

    @Test
    @DisplayName("Rejects overpayments against Invoice balance and against un-invoiced Booking balance")
    void testRecordPayment_RejectsOverpayment() {
        createBookingAndInvoice(3, "100.00", 2); // 200.00 total

        paymentService.recordPayment(3, new BigDecimal("150.00"), PaymentMethod.CASH);
        assertThrows(IllegalStateException.class,
                () -> paymentService.recordPayment(3, new BigDecimal("50.01"), PaymentMethod.CASH));

        // Pre-checkout booking without Invoice still prevents overpayment against booking total
        Booking preBooking = new Booking();
        preBooking.setBookingId(30);
        preBooking.setBookingReference("PRE-30");
        preBooking.setCheckInDate(LocalDate.now());
        preBooking.setCheckOutDate(LocalDate.now().plusDays(1));
        preBooking.setBookingStatus(BookingStatus.CONFIRMED);
        preBooking.setTotalAmount(new BigDecimal("120.00"));
        bookingDAO.save(preBooking);

        assertThrows(IllegalStateException.class,
                () -> paymentService.recordPayment(30, new BigDecimal("120.01"), PaymentMethod.CASH));
        Payment validDeposit = paymentService.recordPayment(30, new BigDecimal("120.00"), PaymentMethod.CASH);
        assertEquals(PaymentTransactionStatus.PAID, validDeposit.getStatus());
    }

    @Test
    @DisplayName("Dual PENDING card confirmations cannot exceed remaining balance when another payment settles first")
    void testConfirmCardPayment_PreventsConcurrentOverpayment() {
        createBookingAndInvoice(4, "100.00", 1); // 100.00 total

        Payment card1 = paymentService.recordPayment(4, new BigDecimal("100.00"), PaymentMethod.CREDIT_CARD);
        Payment card2 = paymentService.recordPayment(4, new BigDecimal("100.00"), PaymentMethod.CREDIT_CARD);

        paymentService.confirmCardPayment(card1.getPaymentId(), true);
        assertThrows(IllegalStateException.class,
                () -> paymentService.confirmCardPayment(card2.getPaymentId(), true));
        assertEquals(new BigDecimal("100.00"), invoiceDAO.findByBookingId(4).getPaidAmount());
    }

    @Test
    @DisplayName("Allows equal-amount legitimate payments without reference while blocking duplicate transactionReference")
    void testRecordPayment_EqualAmountAllowedAndDuplicateReferenceBlocked() {
        createBookingAndInvoice(5, "100.00", 3); // 300.00 total

        // Two equal-amount legitimate cash payments without transactionReference succeed
        Payment p1 = paymentService.recordPayment(5, new BigDecimal("100.00"), PaymentMethod.CASH);
        Payment p2 = paymentService.recordPayment(5, new BigDecimal("100.00"), PaymentMethod.CASH);
        assertNotEquals(p1.getPaymentId(), p2.getPaymentId());
        assertEquals(new BigDecimal("200.00"), invoiceDAO.findByBookingId(5).getPaidAmount());

        // Blank transactionReference normalized to null -> allowed as third equal-amount payment
        Payment p3 = paymentService.recordPayment(5, new BigDecimal("50.00"), PaymentMethod.CASH, "   ");
        assertNull(p3.getTransactionReference());

        // Non-blank transactionReference must be unique
        paymentService.recordPayment(5, new BigDecimal("25.00"), PaymentMethod.CREDIT_CARD, "UNIQUE-REF-99");
        assertThrows(IllegalStateException.class,
                () -> paymentService.recordPayment(5, new BigDecimal("25.00"), PaymentMethod.CREDIT_CARD, " UNIQUE-REF-99 "));
    }

    @Test
    @DisplayName("Atomic rollback leaves Payment absent and Invoice untouched if transaction fails")
    void testRecordPayment_AtomicRollbackOnFailure() {
        createBookingAndInvoice(6, "100.00", 2);
        paymentDAO.setFailNextTransaction(true);

        assertThrows(RuntimeException.class,
                () -> paymentService.recordPayment(6, new BigDecimal("100.00"), PaymentMethod.CASH));

        Invoice inv = invoiceDAO.findByBookingId(6);
        assertEquals(new BigDecimal("0.00"), inv.getPaidAmount());
        assertEquals(PaymentStatus.PENDING, inv.getStatus());
        assertTrue(paymentDAO.findByBookingId(6).isEmpty());
    }

    @Test
    @DisplayName("Validates invalid inputs, non-CONFIRMED bookings, confirmation guards, and query methods")
    void testPayment_ValidationsAndQueries() {
        createBookingAndInvoice(7, "100.00", 2);

        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(0, BigDecimal.TEN, PaymentMethod.CASH));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(7, null, PaymentMethod.CASH));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(7, BigDecimal.ZERO, PaymentMethod.CASH));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(7, new BigDecimal("-5.00"), PaymentMethod.CASH));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(7, new BigDecimal("0.001"), PaymentMethod.CASH));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(7, BigDecimal.TEN, null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(999, BigDecimal.TEN, PaymentMethod.CASH));

        Booking cancelled = new Booking();
        cancelled.setBookingId(8);
        cancelled.setBookingStatus(BookingStatus.CANCELLED);
        cancelled.setTotalAmount(new BigDecimal("100.00"));
        bookingDAO.save(cancelled);
        assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(8, BigDecimal.TEN, PaymentMethod.CASH));

        Payment cash = paymentService.recordPayment(7, new BigDecimal("50.00"), PaymentMethod.CASH);
        assertThrows(IllegalStateException.class, () -> paymentService.confirmCardPayment(cash.getPaymentId(), true));

        assertEquals(1, paymentService.getPaymentsByStatus(PaymentTransactionStatus.PAID).size());
        assertTrue(paymentService.getReceiptDetails(cash.getPaymentId()).contains("Method: CASH"));
        assertEquals(1, paymentService.getPaymentsByDateRange(
                LocalDateTime.now().minusMinutes(5), LocalDateTime.now().plusMinutes(5)).size());
        assertThrows(IllegalArgumentException.class, () -> paymentService.getPaymentsByDateRange(
                LocalDateTime.now(), LocalDateTime.now().minusDays(1)));
    }

    @Test
    @DisplayName("Payment records are permanent and PaymentService exposes no delete methods")
    void testPayment_PermanentRetention() {
        assertEquals(com.hotel.Idao.IGenericDAO.class, com.hotel.Idao.IPaymentDAO.class.getInterfaces()[0]);
        assertEquals(com.hotel.dao.GenericDAO.class, com.hotel.dao.PaymentDAO.class.getSuperclass());
        assertFalse(Arrays.stream(com.hotel.dao.PaymentDAO.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("deleteById")));
        boolean hasDelete = Arrays.stream(PaymentService.class.getMethods())
                .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                        || m.getName().toLowerCase().contains("remove"));
        assertFalse(hasDelete, "PaymentService must never expose delete methods");
    }

    private BigDecimal calculateRemainingBalanceForBooking(int bookingId) {
        Invoice invoice = invoiceDAO.findByBookingId(bookingId);
        if (invoice != null) {
            return invoice.calculateRemainingBalance();
        }
        Booking booking = bookingDAO.findById(bookingId);
        BigDecimal paid = paymentDAO.findByBookingId(bookingId).stream()
                .filter(p -> p.getStatus() == PaymentTransactionStatus.PAID)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return booking.getTotalAmount().subtract(paid).setScale(2, RoundingMode.HALF_UP);
    }

    @Test
    @DisplayName("F-05: confirmCardPayment before invoice exists resolves authoritative Booking from bookingDAO")
    void testConfirmCardPayment_PreCheckoutWithDetachedStubBooking_ResolvesAuthoritativeBooking() {
        Booking booking7 = new Booking();
        booking7.setBookingId(7);
        booking7.setBookingReference("PAY-BK-7");
        booking7.setCheckInDate(LocalDate.now().minusDays(4));
        booking7.setCheckOutDate(LocalDate.now());
        booking7.setBookingStatus(BookingStatus.CONFIRMED);
        booking7.getBookingRooms().add(new BookingRoom(booking7, room, new BigDecimal("100.00")));
        booking7.setTotalAmount(new BigDecimal("400.00"));
        bookingDAO.save(booking7);

        Payment cardPayment = paymentService.recordPayment(
                7, new BigDecimal("250.00"), PaymentMethod.CREDIT_CARD, "TX-DETACHED-7");
        assertEquals(PaymentTransactionStatus.PENDING, cardPayment.getStatus());

        // Simulate a detached Payment whose Booking association only has bookingId=7 and uninitialized/zero total
        Booking detachedProxyStub = new Booking();
        detachedProxyStub.setBookingId(7);
        detachedProxyStub.setTotalAmount(BigDecimal.ZERO);
        cardPayment.setBooking(detachedProxyStub);

        Payment confirmed = paymentService.confirmCardPayment(cardPayment.getPaymentId(), true);
        assertEquals(PaymentTransactionStatus.PAID, confirmed.getStatus());
        assertEquals(new BigDecimal("150.00"), calculateRemainingBalanceForBooking(7));

        // Also verify confirming a PENDING card payment fails if the authoritative booking was later cancelled
        Payment secondCard = paymentService.recordPayment(
                7, new BigDecimal("100.00"), PaymentMethod.DEBIT_CARD, "TX-CANCELLED-7");
        bookingDAO.findById(7).setBookingStatus(BookingStatus.CANCELLED);
        assertThrows(IllegalStateException.class,
                () -> paymentService.confirmCardPayment(secondCard.getPaymentId(), true));
    }

    @Test
    @DisplayName("F-08: Concurrent payments cannot exceed remaining booking balance")
    void testConcurrentPayments_CannotExceedRemainingBalance() throws Exception {
        createBookingAndInvoice(7, "100.00", 4); // 400.00 total

        int threads = 4;
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            new Thread(() -> {
                try {
                    startGate.await();
                    paymentService.recordPayment(
                            7, new BigDecimal("250.00"), PaymentMethod.CASH, "TX-CONC-" + idx);
                    successCount.incrementAndGet();
                } catch (IllegalStateException e) {
                    failureCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneGate.countDown();
                }
            }).start();
        }

        startGate.countDown();
        doneGate.await();

        assertEquals(1, successCount.get(), "Exactly one 250.00 payment can succeed against a 400.00 total");
        assertEquals(3, failureCount.get(), "Remaining concurrent payments exceeding balance must be rejected");
        assertEquals(new BigDecimal("150.00"), calculateRemainingBalanceForBooking(7));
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
}
