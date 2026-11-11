package com.hotel.service;

import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;
import com.hotel.model.Booking;
import com.hotel.model.enums.PaymentMethod;
import com.hotel.model.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Refund entity logic and validation.
 */
class RefundUnitTest {

    private Invoice invoice;
    private Payment payment;
    private Booking booking;

    @BeforeEach
    void setUp() {
        booking = new Booking();
        booking.setBookingReference("TEST-REF-001");

        invoice = new Invoice("INV-REF-001", booking, LocalDate.now(),
                new BigDecimal("1000.00"));
        invoice.recalculate();

        payment = new Payment(invoice, new BigDecimal("500.00"),
                PaymentMethod.CREDIT_CARD, LocalDateTime.now());
        payment.setPaymentStatus(PaymentStatus.COMPLETED);
    }

    // ==================== Successful Refund ====================

    @Test
    @DisplayName("Successful: create refund with valid data")
    void testSuccessfulRefundCreation() {
        Refund refund = new Refund(payment, new BigDecimal("200.00"),
                "Guest complaint", LocalDateTime.now());
        refund.setRefundStatus(PaymentStatus.COMPLETED);

        assertEquals(new BigDecimal("200.00"), refund.getRefundAmount());
        assertEquals("Guest complaint", refund.getReason());
        assertEquals(PaymentStatus.COMPLETED, refund.getRefundStatus());
    }

    // ==================== Failed Refund ====================

    @Test
    @DisplayName("Failed: refund with zero amount should throw")
    void testZeroRefundThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Refund(payment, BigDecimal.ZERO, "Test reason", LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: refund with negative amount should throw")
    void testNegativeRefundThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Refund(payment, new BigDecimal("-50.00"), "Test reason", LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: refund with null payment should throw")
    void testNullPaymentThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Refund(null, new BigDecimal("100.00"), "Reason", LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: refund with null reason should throw")
    void testNullReasonThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Refund(payment, new BigDecimal("100.00"), null, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: refund with empty reason should throw")
    void testEmptyReasonThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Refund(payment, new BigDecimal("100.00"), "  ", LocalDateTime.now())
        );
    }

    // ==================== Pending Refund ====================

    @Test
    @DisplayName("Pending: default refund status is PENDING")
    void testDefaultRefundStatusIsPending() {
        Refund refund = new Refund(payment, new BigDecimal("100.00"),
                "Early check-out", LocalDateTime.now());

        assertEquals(PaymentStatus.PENDING, refund.getRefundStatus());
    }

    // ==================== Partial Refund ====================

    @Test
    @DisplayName("Partial: refund less than payment amount")
    void testPartialRefund() {
        Refund refund = new Refund(payment, new BigDecimal("200.00"),
                "Partial refund", LocalDateTime.now());
        refund.setRefundStatus(PaymentStatus.COMPLETED);

        // Add refund to payment's refund list
        payment.getRefunds().add(refund);

        assertEquals(new BigDecimal("200.00"), payment.getTotalRefunded());
        assertEquals(new BigDecimal("300.00"), payment.getRefundableAmount());
        assertFalse(payment.isFullyRefunded());
    }

    // ==================== Refund Limit Validation ====================

    @Test
    @DisplayName("Limit: total refunds should not exceed payment amount")
    void testRefundLimitValidation() {
        // First refund: 300
        Refund refund1 = new Refund(payment, new BigDecimal("300.00"),
                "Service issue", LocalDateTime.now());
        refund1.setRefundStatus(PaymentStatus.COMPLETED);
        payment.getRefunds().add(refund1);

        // After first refund: refundable = 500 - 300 = 200
        assertEquals(new BigDecimal("200.00"), payment.getRefundableAmount());

        // Second refund: 200
        Refund refund2 = new Refund(payment, new BigDecimal("200.00"),
                "Room not clean", LocalDateTime.now());
        refund2.setRefundStatus(PaymentStatus.COMPLETED);
        payment.getRefunds().add(refund2);

        // After second refund: refundable = 500 - 500 = 0
        assertEquals(new BigDecimal("0.00"), payment.getRefundableAmount());
        assertTrue(payment.isFullyRefunded());
    }

    @Test
    @DisplayName("Limit: pending refund should not count toward refunded total")
    void testPendingRefundNotCounted() {
        Refund pendingRefund = new Refund(payment, new BigDecimal("100.00"),
                "Under review", LocalDateTime.now());
        pendingRefund.setRefundStatus(PaymentStatus.PENDING);
        payment.getRefunds().add(pendingRefund);

        // Pending refunds are NOT counted
        assertEquals(new BigDecimal("0.00"), payment.getTotalRefunded());
        assertEquals(new BigDecimal("500.00"), payment.getRefundableAmount());
    }

    @Test
    @DisplayName("Limit: failed refund should not count toward refunded total")
    void testFailedRefundNotCounted() {
        Refund failedRefund = new Refund(payment, new BigDecimal("100.00"),
                "Bank error", LocalDateTime.now());
        failedRefund.setRefundStatus(PaymentStatus.FAILED);
        payment.getRefunds().add(failedRefund);

        assertEquals(new BigDecimal("0.00"), payment.getTotalRefunded());
        assertEquals(new BigDecimal("500.00"), payment.getRefundableAmount());
    }

    // ==================== Invoice Refund Registration ====================

    @Test
    @DisplayName("Invoice: register refund should reduce paid amount on invoice")
    void testInvoiceRefundRegistration() {
        invoice.registerPayment(new BigDecimal("500.00")); // paid 500
        invoice.registerRefund(new BigDecimal("200.00")); // refund 200

        assertEquals(new BigDecimal("300.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("700.00"), invoice.getRemainingBalance());
    }

    @Test
    @DisplayName("Setter: setRefundAmount rejects negative values")
    void testSetRefundAmountNegativeThrows() {
        Refund refund = new Refund(payment, new BigDecimal("100.00"),
                "Test", LocalDateTime.now());
        assertThrows(IllegalArgumentException.class, () ->
                refund.setRefundAmount(new BigDecimal("-50.00"))
        );
    }
}
