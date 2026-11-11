package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.model.*;
import com.hotel.model.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RefundServiceUnitTest {

    private FakeInvoiceDAO invoiceDAO;
    private FakePaymentDAO paymentDAO;
    private FakeRefundDAO refundDAO;
    private InMemoryBookingDAO bookingDAO;
    private PaymentService paymentService;
    private RefundService refundService;

    private Room room;

    @BeforeEach
    void setUp() {
        invoiceDAO = new FakeInvoiceDAO();
        paymentDAO = new FakePaymentDAO(invoiceDAO);
        refundDAO = new FakeRefundDAO(paymentDAO, invoiceDAO);
        bookingDAO = new InMemoryBookingDAO();
        paymentService = new PaymentService(paymentDAO, bookingDAO, invoiceDAO, refundDAO);
        refundService = new RefundService(refundDAO, paymentDAO, invoiceDAO);

        room = new Room("101", 2, new BigDecimal("100.00"), RoomStatus.AVAILABLE);
        room.setRoomId(1);
    }

    private Payment createPaidBookingInvoiceAndPayment(int bookingId, String rate, int nights, String payAmount) {
        Booking booking = new Booking();
        booking.setBookingId(bookingId);
        booking.setBookingReference("REF-BK-" + bookingId);
        booking.setCheckInDate(LocalDate.now().minusDays(nights));
        booking.setCheckOutDate(LocalDate.now());
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.getBookingRooms().add(new BookingRoom(booking, room, new BigDecimal(rate)));
        booking.setTotalAmount(new BigDecimal(rate).multiply(BigDecimal.valueOf(nights)));
        bookingDAO.save(booking);

        Invoice invoice = new Invoice();
        invoice.generateInvoice(booking);
        invoiceDAO.save(invoice);

        return paymentService.recordPayment(bookingId, new BigDecimal(payAmount), PaymentMethod.CASH);
    }

    @Test
    @DisplayName("Refund PENDING and FAILED do not modify PaymentTransactionStatus or Invoice balance; only COMPLETED updates both")
    void testRefund_PendingAndFailedVsCompletedLifecycle() {
        Payment payment = createPaidBookingInvoiceAndPayment(1, "100.00", 2, "200.00");
        Invoice invoice = invoiceDAO.findByBookingId(1);

        // Create PENDING refund
        Refund pending1 = refundService.createRefundRequest(payment.getPaymentId(), new BigDecimal("80.00"), "Guest canceled service");
        assertEquals(RefundStatus.PENDING, pending1.getStatus());
        assertEquals(PaymentTransactionStatus.PAID, paymentDAO.findById(payment.getPaymentId()).getStatus());
        assertEquals(new BigDecimal("200.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PAID, invoice.getStatus());

        // Fail PENDING -> FAILED, still zero effect on Payment & Invoice
        Refund failed = refundService.failRefund(pending1.getRefundId());
        assertEquals(RefundStatus.FAILED, failed.getStatus());
        assertEquals(PaymentTransactionStatus.PAID, payment.getStatus());
        assertEquals(new BigDecimal("200.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PAID, invoice.getStatus());

        // Create another PENDING and complete it -> updates Payment & Invoice
        Refund pending2 = refundService.createRefundRequest(payment.getPaymentId(), new BigDecimal("80.00"), "Approved partial refund");
        Refund completed = refundService.completeRefund(pending2.getRefundId());

        assertEquals(RefundStatus.COMPLETED, completed.getStatus());
        assertEquals(PaymentTransactionStatus.PARTIALLY_REFUNDED, payment.getStatus());
        assertEquals(new BigDecimal("120.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.getStatus());
        assertEquals(new BigDecimal("80.00"), invoice.calculateRemainingBalance());
        assertEquals(new BigDecimal("120.00"), refundService.getRemainingRefundableAmount(payment.getPaymentId()));
    }

    @Test
    @DisplayName("Supports multiple legitimate partial refunds up to original Payment amount and transitions to REFUNDED")
    void testRefund_MultiplePartialRefundsAndCumulativeLimit() {
        Payment payment = createPaidBookingInvoiceAndPayment(2, "100.00", 3, "300.00");
        Invoice invoice = invoiceDAO.findByBookingId(2);

        refundService.processRefund(payment.getPaymentId(), new BigDecimal("100.00"), "Partial 1");
        assertEquals(PaymentTransactionStatus.PARTIALLY_REFUNDED, payment.getStatus());
        assertEquals(new BigDecimal("200.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PARTIALLY_PAID, invoice.getStatus());

        refundService.processRefund(payment.getPaymentId(), new BigDecimal("50.00"), "Partial 2");
        assertEquals(PaymentTransactionStatus.PARTIALLY_REFUNDED, payment.getStatus());
        assertEquals(new BigDecimal("150.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("150.00"), refundService.getRemainingRefundableAmount(payment.getPaymentId()));

        // Over cumulative limit rejected
        assertThrows(IllegalStateException.class,
                () -> refundService.processRefund(payment.getPaymentId(), new BigDecimal("150.01"), "Too much"));

        // Exact remaining 150.00 succeeds -> Payment REFUNDED, Invoice REFUNDED
        refundService.processRefund(payment.getPaymentId(), new BigDecimal("150.00"), "Final partial");
        assertEquals(PaymentTransactionStatus.REFUNDED, payment.getStatus());
        assertEquals(new BigDecimal("300.00"), refundService.getCumulativeCompletedRefundAmount(payment.getPaymentId()));
        assertEquals(new BigDecimal("0.00"), refundService.getRemainingRefundableAmount(payment.getPaymentId()));
        assertEquals(new BigDecimal("0.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.REFUNDED, invoice.getStatus());

        // Further refund rejected once REFUNDED
        assertThrows(IllegalStateException.class,
                () -> refundService.processRefund(payment.getPaymentId(), new BigDecimal("1.00"), "Extra"));
    }

    @Test
    @DisplayName("Two competing pending refund requests cannot exceed original payment amount on completion")
    void testRefund_CompetingPendingRequestsPreventOverRefund() {
        Payment payment = createPaidBookingInvoiceAndPayment(3, "100.00", 1, "100.00");

        Refund r1 = refundService.createRefundRequest(payment.getPaymentId(), new BigDecimal("60.00"), "Pending A");
        Refund r2 = refundService.createRefundRequest(payment.getPaymentId(), new BigDecimal("60.00"), "Pending B");

        refundService.completeRefund(r1.getRefundId());
        assertThrows(IllegalStateException.class, () -> refundService.completeRefund(r2.getRefundId()));
        assertEquals(RefundStatus.PENDING, refundDAO.findById(r2.getRefundId()).getStatus());
        assertEquals(new BigDecimal("60.00"), refundService.getCumulativeCompletedRefundAmount(payment.getPaymentId()));
    }

    @Test
    @DisplayName("Rejects refunds for PENDING or FAILED payments and rejects invalid state transitions")
    void testRefund_InvalidPaymentStateAndTerminalTransitions() {
        Booking booking = new Booking();
        booking.setBookingId(4);
        booking.setBookingReference("REF-4");
        booking.setCheckInDate(LocalDate.now());
        booking.setCheckOutDate(LocalDate.now().plusDays(1));
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setTotalAmount(new BigDecimal("100.00"));
        bookingDAO.save(booking);

        Payment cardPending = paymentService.recordPayment(4, new BigDecimal("100.00"), PaymentMethod.CREDIT_CARD);
        assertThrows(IllegalStateException.class,
                () -> refundService.processRefund(cardPending.getPaymentId(), new BigDecimal("50.00"), "Cannot refund pending"));

        paymentService.confirmCardPayment(cardPending.getPaymentId(), false); // FAILED
        assertThrows(IllegalStateException.class,
                () -> refundService.processRefund(cardPending.getPaymentId(), new BigDecimal("50.00"), "Cannot refund failed"));

        Payment paid = paymentService.recordPayment(4, new BigDecimal("100.00"), PaymentMethod.CASH);
        Refund completed = refundService.processRefund(paid.getPaymentId(), new BigDecimal("40.00"), "Done");
        assertThrows(IllegalStateException.class, () -> refundService.failRefund(completed.getRefundId()));
        assertThrows(IllegalStateException.class, () -> refundService.completeRefund(completed.getRefundId()));
    }

    @Test
    @DisplayName("Atomic rollback restores Payment and Invoice when Refund persistence fails")
    void testRefund_AtomicRollbackOnFailure() {
        Payment payment = createPaidBookingInvoiceAndPayment(5, "100.00", 2, "200.00");
        Invoice invoice = invoiceDAO.findByBookingId(5);

        refundDAO.setFailNextTransaction(true);
        assertThrows(RuntimeException.class,
                () -> refundService.processRefund(payment.getPaymentId(), new BigDecimal("50.00"), "Failure test"));

        assertEquals(PaymentTransactionStatus.PAID, paymentDAO.findById(payment.getPaymentId()).getStatus());
        assertEquals(new BigDecimal("200.00"), invoice.getPaidAmount());
        assertEquals(PaymentStatus.PAID, invoice.getStatus());
        assertTrue(refundDAO.findByPaymentId(payment.getPaymentId()).isEmpty());
    }

    @Test
    @DisplayName("Validates positive IDs, positive amount, non-blank reason, and status separation (RefundStatus vs PaymentStatus)")
    void testRefund_ValidationAndEnumSeparation() throws NoSuchFieldException {
        assertEquals(RefundStatus.class, Refund.class.getDeclaredField("status").getType());
        assertEquals(PaymentStatus.class, Invoice.class.getDeclaredField("status").getType());
        assertEquals(PaymentTransactionStatus.class, Payment.class.getDeclaredField("status").getType());

        Payment payment = createPaidBookingInvoiceAndPayment(6, "100.00", 1, "100.00");

        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(0, BigDecimal.TEN, "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(999, BigDecimal.TEN, "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(payment.getPaymentId(), null, "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(payment.getPaymentId(), BigDecimal.ZERO, "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(payment.getPaymentId(), new BigDecimal("-10.00"), "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(payment.getPaymentId(), new BigDecimal("0.004"), "Reason"));
        assertThrows(IllegalArgumentException.class, () -> refundService.processRefund(payment.getPaymentId(), BigDecimal.TEN, "   "));

        Refund saved = refundService.processRefund(payment.getPaymentId(), new BigDecimal("25.00"), "Clean reason");
        assertTrue(refundService.getRefundDetails(saved.getRefundId()).contains("Status: COMPLETED"));
    }

    @Test
    @DisplayName("Refund records are permanent and RefundService exposes no delete methods")
    void testRefund_PermanentRetention() {
        assertEquals(com.hotel.Idao.IGenericDAO.class, com.hotel.Idao.IRefundDAO.class.getInterfaces()[0]);
        assertEquals(com.hotel.dao.GenericDAO.class, com.hotel.dao.RefundDAO.class.getSuperclass());
        assertFalse(Arrays.stream(com.hotel.dao.RefundDAO.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("deleteById")));
        boolean hasDelete = Arrays.stream(RefundService.class.getMethods())
                .anyMatch(m -> m.getName().toLowerCase().contains("delete")
                        || m.getName().toLowerCase().contains("remove"));
        assertFalse(hasDelete, "RefundService must never expose delete methods");
    }

    @Test
    @DisplayName("F-08: Concurrent refunds cannot exceed original payment amount")
    void testConcurrentRefunds_CannotExceedOriginalPaymentAmount() throws Exception {
        Payment payment = createPaidBookingInvoiceAndPayment(11, "100.00", 2, "200.00");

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
                    refundService.processRefund(
                            payment.getPaymentId(), new BigDecimal("150.00"), "Concurrent refund " + idx);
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

        assertEquals(1, successCount.get(), "Exactly one 150.00 refund can succeed against a 200.00 payment");
        assertEquals(3, failureCount.get(), "Remaining concurrent refunds exceeding 200.00 must be rejected");
        assertEquals(new BigDecimal("150.00"), refundService.getCumulativeCompletedRefundAmount(payment.getPaymentId()));
        assertEquals(new BigDecimal("50.00"), refundService.getRemainingRefundableAmount(payment.getPaymentId()));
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
