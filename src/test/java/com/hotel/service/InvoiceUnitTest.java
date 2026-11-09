package com.hotel.service;

import com.hotel.model.Invoice;
import com.hotel.model.Booking;
import com.hotel.model.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Invoice financial calculations and validation.
 * Tests all calculation logic without database dependencies.
 */
class InvoiceUnitTest {

    private Invoice invoice;
    private Booking booking;

    @BeforeEach
    void setUp() {
        booking = new Booking();
        booking.setBookingReference("TEST-INV-001");
        booking.setCheckInDate(LocalDate.now().plusDays(1));
        booking.setCheckOutDate(LocalDate.now().plusDays(4));

        invoice = new Invoice("INV-001", booking, LocalDate.now(),
                new BigDecimal("1000.00"));
    }

    // ==================== Subtotal Calculation ====================

    @Test
    @DisplayName("Subtotal: should be set correctly on creation")
    void testSubtotalSetCorrectly() {
        assertEquals(new BigDecimal("1000.00"), invoice.getSubtotal());
    }

    @Test
    @DisplayName("Subtotal: negative value should throw IllegalArgumentException")
    void testNegativeSubtotalThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                invoice.setSubtotal(new BigDecimal("-100.00"))
        );
    }

    // ==================== Discount Calculation ====================

    @Test
    @DisplayName("Discount: 10% discount on 1000.00 should yield discountAmount = 100.00")
    void testDiscountPercentageCalculation() {
        invoice.setDiscountPercentage(new BigDecimal("10.00"));
        invoice.recalculate();

        assertEquals(new BigDecimal("100.00"), invoice.getDiscountAmount());
    }

    @Test
    @DisplayName("Discount: percentage > 100 should throw IllegalArgumentException")
    void testDiscountPercentageOver100Throws() {
        assertThrows(IllegalArgumentException.class, () ->
                invoice.setDiscountPercentage(new BigDecimal("101.00"))
        );
    }

    @Test
    @DisplayName("Discount: negative percentage should throw IllegalArgumentException")
    void testNegativeDiscountPercentageThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                invoice.setDiscountPercentage(new BigDecimal("-5.00"))
        );
    }

    @Test
    @DisplayName("Discount: 0% discount should yield discountAmount = 0.00")
    void testZeroDiscountPercentage() {
        invoice.setDiscountPercentage(BigDecimal.ZERO);
        invoice.recalculate();

        assertEquals(new BigDecimal("0.00"), invoice.getDiscountAmount());
    }

    // ==================== Tax Calculation ====================

    @Test
    @DisplayName("Tax: 14% on 900 (after 10% discount) should be 126.00")
    void testTaxCalculation() {
        invoice.setDiscountPercentage(new BigDecimal("10.00"));
        invoice.setTaxRate(new BigDecimal("14.00"));
        invoice.recalculate();

        // afterDiscount = 1000 - 100 = 900
        // tax = 900 * 14% = 126.00
        assertEquals(new BigDecimal("126.00"), invoice.getTaxAmount());
    }

    @Test
    @DisplayName("Tax: rate > 100 should throw IllegalArgumentException")
    void testTaxRateOver100Throws() {
        assertThrows(IllegalArgumentException.class, () ->
                invoice.setTaxRate(new BigDecimal("150.00"))
        );
    }

    @Test
    @DisplayName("Tax: negative rate should throw IllegalArgumentException")
    void testNegativeTaxRateThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                invoice.setTaxRate(new BigDecimal("-5.00"))
        );
    }

    // ==================== Total Calculation ====================

    @Test
    @DisplayName("Total: 1000 - 10% discount + 14% tax = 1026.00")
    void testTotalCalculation() {
        invoice.setDiscountPercentage(new BigDecimal("10.00"));
        invoice.setTaxRate(new BigDecimal("14.00"));
        invoice.recalculate();

        // subtotal = 1000
        // discount = 100
        // afterDiscount = 900
        // tax = 126
        // total = 1026
        assertEquals(new BigDecimal("1026.00"), invoice.getTotalAmount());
    }

    @Test
    @DisplayName("Total: no discount, no tax should equal subtotal")
    void testTotalWithNoDiscountNoTax() {
        invoice.recalculate();
        assertEquals(new BigDecimal("1000.00"), invoice.getTotalAmount());
    }

    @Test
    @DisplayName("Total: 100% discount should yield total = 0.00 (tax on 0)")
    void testFullDiscountYieldsZeroTotal() {
        invoice.setDiscountPercentage(new BigDecimal("100.00"));
        invoice.setTaxRate(new BigDecimal("14.00"));
        invoice.recalculate();

        assertEquals(new BigDecimal("0.00"), invoice.getTotalAmount());
    }

    // ==================== Paid Amount ====================

    @Test
    @DisplayName("Paid: initial paid amount should be 0.00")
    void testInitialPaidAmountIsZero() {
        invoice.recalculate();
        assertEquals(new BigDecimal("0.00"), invoice.getPaidAmount());
    }

    @Test
    @DisplayName("Paid: register 500.00 payment on 1000.00 invoice")
    void testPartialPayment() {
        invoice.recalculate(); // total = 1000
        invoice.registerPayment(new BigDecimal("500.00"));

        assertEquals(new BigDecimal("500.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("500.00"), invoice.getRemainingBalance());
    }

    @Test
    @DisplayName("Paid: register full payment should leave 0 balance")
    void testFullPayment() {
        invoice.recalculate(); // total = 1000
        invoice.registerPayment(new BigDecimal("1000.00"));

        assertEquals(new BigDecimal("1000.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("0.00"), invoice.getRemainingBalance());
        assertEquals(PaymentStatus.COMPLETED, invoice.getInvoiceStatus());
    }

    // ==================== Outstanding Balance ====================

    @Test
    @DisplayName("Balance: initial balance should equal total amount")
    void testInitialBalanceEqualsTotal() {
        invoice.recalculate();
        assertEquals(invoice.getTotalAmount(), invoice.getRemainingBalance());
    }

    @Test
    @DisplayName("Balance: after partial payment should reflect remaining")
    void testBalanceAfterPartialPayment() {
        invoice.setDiscountPercentage(new BigDecimal("10.00"));
        invoice.setTaxRate(new BigDecimal("14.00"));
        invoice.recalculate(); // total = 1026
        invoice.registerPayment(new BigDecimal("500.00"));

        assertEquals(new BigDecimal("526.00"), invoice.getRemainingBalance());
    }

    // ==================== Invalid Financial Values ====================

    @Test
    @DisplayName("Invalid: payment exceeding total should throw IllegalStateException")
    void testOverpaymentThrows() {
        invoice.recalculate(); // total = 1000
        assertThrows(IllegalStateException.class, () ->
                invoice.registerPayment(new BigDecimal("1500.00"))
        );
    }

    @Test
    @DisplayName("Invalid: zero payment should throw IllegalArgumentException")
    void testZeroPaymentThrows() {
        invoice.recalculate();
        assertThrows(IllegalArgumentException.class, () ->
                invoice.registerPayment(BigDecimal.ZERO)
        );
    }

    @Test
    @DisplayName("Invalid: negative payment should throw IllegalArgumentException")
    void testNegativePaymentThrows() {
        invoice.recalculate();
        assertThrows(IllegalArgumentException.class, () ->
                invoice.registerPayment(new BigDecimal("-100.00"))
        );
    }

    @Test
    @DisplayName("Invalid: null invoice number should throw on creation")
    void testNullInvoiceNumberThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Invoice(null, booking, LocalDate.now(), new BigDecimal("100.00"))
        );
    }

    @Test
    @DisplayName("Invalid: null booking should throw on creation")
    void testNullBookingThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new Invoice("INV-X", null, LocalDate.now(), new BigDecimal("100.00"))
        );
    }

    // ==================== Refund Registration ====================

    @Test
    @DisplayName("Refund: register refund should reduce paid amount")
    void testRefundRegistration() {
        invoice.recalculate();
        invoice.registerPayment(new BigDecimal("1000.00"));
        assertEquals(PaymentStatus.COMPLETED, invoice.getInvoiceStatus());

        invoice.registerRefund(new BigDecimal("200.00"));
        assertEquals(new BigDecimal("800.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("200.00"), invoice.getRemainingBalance());
        assertEquals(PaymentStatus.PENDING, invoice.getInvoiceStatus());
    }

    @Test
    @DisplayName("Refund: refund exceeding paid amount should throw")
    void testRefundExceedingPaidThrows() {
        invoice.recalculate();
        invoice.registerPayment(new BigDecimal("500.00"));

        assertThrows(IllegalStateException.class, () ->
                invoice.registerRefund(new BigDecimal("600.00"))
        );
    }

    // ==================== Multiple Payments ====================

    @Test
    @DisplayName("Multiple payments: two partial payments should accumulate")
    void testMultiplePartialPayments() {
        invoice.recalculate(); // total = 1000
        invoice.registerPayment(new BigDecimal("300.00"));
        invoice.registerPayment(new BigDecimal("400.00"));

        assertEquals(new BigDecimal("700.00"), invoice.getPaidAmount());
        assertEquals(new BigDecimal("300.00"), invoice.getRemainingBalance());
    }

    @Test
    @DisplayName("Multiple payments: third payment exceeding balance should throw")
    void testThirdPaymentExceedingBalanceThrows() {
        invoice.recalculate(); // total = 1000
        invoice.registerPayment(new BigDecimal("400.00"));
        invoice.registerPayment(new BigDecimal("400.00"));

        assertThrows(IllegalStateException.class, () ->
                invoice.registerPayment(new BigDecimal("300.00"))
        );
    }

    // ==================== Precision and Rounding ====================

    @Test
    @DisplayName("Precision: fractional discount should round to 2 decimal places")
    void testFractionalDiscountRounding() {
        invoice.setSubtotal(new BigDecimal("999.99"));
        invoice.setDiscountPercentage(new BigDecimal("33.33"));
        invoice.recalculate();

        // 999.99 * 33.33% = 333.2967 -> rounds to 333.30
        assertEquals(new BigDecimal("333.30"), invoice.getDiscountAmount());
    }
}
