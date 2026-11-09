package com.hotel.service;

import com.hotel.model.Invoice;
import com.hotel.model.Payment;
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
 * Unit tests for Payment entity logic.
 */
class PaymentUnitTest {

    private Invoice invoice;
    private Booking booking;

    @BeforeEach
    void setUp() {
        booking = new Booking();
        booking.setBookingReference("TEST-PAY-001");

        invoice = new Invoice("INV-PAY-001", booking, LocalDate.now(),
                new BigDecimal("1000.00"));
        invoice.recalculate();
    }

    // ==================== Successful Payment ====================

    @Test
    @DisplayName("Successful: create payment with valid data")
    void testSuccessfulPaymentCreation() {
        Payment payment = new Payment(invoice, new BigDecimal("500.00"),
                PaymentMethod.CREDIT_CARD, LocalDateTime.now());
        payment.setPaymentStatus(PaymentStatus.COMPLETED);

        assertEquals(new BigDecimal("500.00"), payment.getAmount());
        assertEquals(PaymentMethod.CREDIT_CARD, payment.getPaymentMethod());
        assertEquals(PaymentStatus.COMPLETED, payment.getPaymentStatus());
    }

    // ==================== Failed Payment ====================

    @Test
    @DisplayName("Failed: payment with zero amount should throw")
    void testZeroAmountThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Payment(invoice, BigDecimal.ZERO, PaymentMethod.CASH, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: payment with negative amount should throw")
    void testNegativeAmountThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Payment(invoice, new BigDecimal("-100.00"),
                        PaymentMethod.CASH, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: payment with null invoice should throw")
    void testNullInvoiceThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Payment(null, new BigDecimal("100.00"),
                        PaymentMethod.CASH, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Failed: payment with null method should throw")
    void testNullMethodThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Payment(invoice, new BigDecimal("100.00"),
                        null, LocalDateTime.now())
        );
    }

    // ==================== Multiple Payments ====================

    @Test
    @DisplayName("Multiple: register two payments on invoice")
    void testMultiplePaymentsOnInvoice() {
        // First payment
        invoice.registerPayment(new BigDecimal("400.00"));
        assertEquals(new BigDecimal("600.00"), invoice.getRemainingBalance());

        // Second payment
        invoice.registerPayment(new BigDecimal("600.00"));
        assertEquals(new BigDecimal("0.00"), invoice.getRemainingBalance());
        assertEquals(PaymentStatus.COMPLETED, invoice.getInvoiceStatus());
    }

    // ==================== Overpayment Prevention ====================

    @Test
    @DisplayName("Overpayment: payment exceeding balance should throw")
    void testOverpaymentPrevention() {
        invoice.registerPayment(new BigDecimal("800.00"));

        assertThrows(IllegalStateException.class, () ->
                invoice.registerPayment(new BigDecimal("300.00"))
        );
    }

    // ==================== Refund Tracking ====================

    @Test
    @DisplayName("Refund tracking: getTotalRefunded for payment with no refunds")
    void testTotalRefundedEmpty() {
        Payment payment = new Payment(invoice, new BigDecimal("500.00"),
                PaymentMethod.CREDIT_CARD, LocalDateTime.now());
        payment.setPaymentStatus(PaymentStatus.COMPLETED);

        assertEquals(new BigDecimal("0.00"), payment.getTotalRefunded());
    }

    @Test
    @DisplayName("Refundable: only completed payments are refundable")
    void testRefundableAmountPendingPayment() {
        Payment payment = new Payment(invoice, new BigDecimal("500.00"),
                PaymentMethod.CREDIT_CARD, LocalDateTime.now());
        // Status is PENDING by default

        assertEquals(new BigDecimal("0.00"), payment.getRefundableAmount());
    }

    @Test
    @DisplayName("Refundable: completed payment with no refunds")
    void testRefundableAmountCompletedNoRefunds() {
        Payment payment = new Payment(invoice, new BigDecimal("500.00"),
                PaymentMethod.CREDIT_CARD, LocalDateTime.now());
        payment.setPaymentStatus(PaymentStatus.COMPLETED);

        assertEquals(new BigDecimal("500.00"), payment.getRefundableAmount());
    }

    // ==================== Payment Setter Validation ====================

    @Test
    @DisplayName("Setter: setting negative amount via setter should throw")
    void testSetNegativeAmountThrows() {
        Payment payment = new Payment(invoice, new BigDecimal("100.00"),
                PaymentMethod.CASH, LocalDateTime.now());

        assertThrows(IllegalArgumentException.class, () ->
                payment.setAmount(new BigDecimal("-50.00"))
        );
    }

    @Test
    @DisplayName("Setter: transaction reference can be set")
    void testTransactionReference() {
        Payment payment = new Payment(invoice, new BigDecimal("100.00"),
                PaymentMethod.BANK_TRANSFER, LocalDateTime.now());
        payment.setTransactionReference("TXN-12345");

        assertEquals("TXN-12345", payment.getTransactionReference());
    }
}
