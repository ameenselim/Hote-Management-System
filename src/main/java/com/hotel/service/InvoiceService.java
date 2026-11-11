package com.hotel.service;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.model.Booking;
import com.hotel.model.Invoice;
import com.hotel.model.Stay;
import com.hotel.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Service class for managing invoices.
 * Handles invoice creation, financial calculations, and payment tracking.
 */
public class InvoiceService {

    private static final int MONEY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final IInvoiceDAO invoiceDAO;

    public InvoiceService(IInvoiceDAO invoiceDAO) {
        this.invoiceDAO = invoiceDAO;
    }

    /**
     * Creates a new invoice for a booking.
     * Calculates totals based on provided subtotal, discount, and tax rate.
     */
    public Invoice createInvoice(String invoiceNumber, Booking booking, BigDecimal subtotal,
                                 BigDecimal discountPercentage, BigDecimal taxRate) {
        if (invoiceNumber == null || invoiceNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Invoice number cannot be null or empty.");
        }
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal cannot be null or negative.");
        }

        Invoice invoice = new Invoice(invoiceNumber, booking, LocalDate.now(), subtotal);

        if (discountPercentage != null) {
            invoice.setDiscountPercentage(discountPercentage);
        }
        if (taxRate != null) {
            invoice.setTaxRate(taxRate);
        }

        // Recalculate all derived fields
        invoice.recalculate();

        invoiceDAO.save(invoice);
        return invoice;
    }

    /**
     * Creates a new invoice for a booking with an associated Stay.
     */
    public Invoice createInvoiceForStay(String invoiceNumber, Booking booking, Stay stay,
                                        BigDecimal subtotal, BigDecimal discountPercentage,
                                        BigDecimal taxRate) {
        Invoice invoice = createInvoice(invoiceNumber, booking, subtotal,
                discountPercentage, taxRate);
        invoice.setStay(stay);
        return invoiceDAO.update(invoice);
    }

    /**
     * Retrieves an invoice by ID.
     */
    public Invoice getInvoiceById(int invoiceId) {
        return invoiceDAO.findById(invoiceId);
    }

    /**
     * Retrieves an invoice by invoice number.
     */
    public Invoice getInvoiceByNumber(String invoiceNumber) {
        return invoiceDAO.findByInvoiceNumber(invoiceNumber);
    }

    /**
     * Retrieves all invoices for a booking.
     */
    public List<Invoice> getInvoicesByBookingId(int bookingId) {
        return invoiceDAO.findByBookingId(bookingId);
    }

    /**
     * Registers a payment on an invoice.
     * Updates the paid amount and remaining balance.
     */
    public void registerPayment(Invoice invoice, BigDecimal amount) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive.");
        }
        invoice.registerPayment(amount);
        invoiceDAO.update(invoice);
    }

    /**
     * Recalculates the outstanding balance on an invoice.
     */
    public BigDecimal recalculateBalance(int invoiceId) {
        Invoice invoice = invoiceDAO.findById(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice not found with ID: " + invoiceId);
        }
        invoice.recalculate();
        invoiceDAO.update(invoice);
        return invoice.getRemainingBalance();
    }

    /**
     * Recalculates invoice totals from current subtotal, discount, and tax settings.
     */
    public Invoice recalculateInvoice(Invoice invoice) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice cannot be null.");
        }
        invoice.recalculate();
        return invoiceDAO.update(invoice);
    }
}
