package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.Idao.IRefundDAO;
import com.hotel.Idao.IStayDAO;
import com.hotel.model.Booking;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Stay;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.PaymentStatus;
import com.hotel.model.enums.PaymentTransactionStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Business service for immutable final-checkout Invoice management.
 * Supports permanent retention (no update-charges or delete operations).
 */
public class InvoiceService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final IInvoiceDAO invoiceDAO;
    private final IBookingDAO bookingDAO;
    private final IStayDAO stayDAO;
    private final IPaymentDAO paymentDAO;
    private final IRefundDAO refundDAO;

    public InvoiceService(IInvoiceDAO invoiceDAO,
                          IBookingDAO bookingDAO,
                          IStayDAO stayDAO,
                          IPaymentDAO paymentDAO,
                          IRefundDAO refundDAO) {
        this.invoiceDAO = Objects.requireNonNull(invoiceDAO, "invoiceDAO cannot be null.");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.stayDAO = Objects.requireNonNull(stayDAO, "stayDAO cannot be null.");
        this.paymentDAO = Objects.requireNonNull(paymentDAO, "paymentDAO cannot be null.");
        this.refundDAO = Objects.requireNonNull(refundDAO, "refundDAO cannot be null.");
    }

    public Invoice generateInvoice(int bookingId) {
        return generateInvoice(bookingId, ZERO, ZERO);
    }

    /**
     * Generates and persists the single immutable Invoice for a Booking after final checkout.
     * Taxes and discounts default to 0.00 when null.
     */
    public Invoice generateInvoice(int bookingId, BigDecimal taxes, BigDecimal discounts) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }

        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + bookingId);
        }

        if (booking.getBookingStatus() == BookingStatus.CANCELLED
                || booking.getBookingStatus() == BookingStatus.PENDING) {
            throw new IllegalStateException("Invoice cannot be generated for a " + booking.getBookingStatus() + " booking.");
        }

        List<Stay> stays = stayDAO.findByBookingId(bookingId);
        if (stays == null || stays.isEmpty()) {
            throw new IllegalStateException("Invoice can only be generated at final checkout after at least one Stay.");
        }

        boolean anyActiveStay = stays.stream().anyMatch(s -> s != null && s.isActive());
        if (anyActiveStay) {
            throw new IllegalStateException("Invoice cannot be generated before final checkout: active stays remain.");
        }

        Invoice invoice = prepareInvoiceForCheckout(booking, taxes, discounts);
        invoiceDAO.save(invoice);
        return invoice;
    }

    /**
     * Builds a sealed Invoice snapshot for final checkout without persisting it directly,
     * allowing StayService/StayDAO to persist it atomically with the final Stay checkout.
     */
    public Invoice prepareInvoiceForCheckout(Booking booking, BigDecimal taxes, BigDecimal discounts) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        int bookingId = booking.getBookingId();
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        if (invoiceDAO.existsByBookingId(bookingId)) {
            throw new IllegalStateException("An invoice has already been issued for Booking ID: " + bookingId);
        }

        Invoice invoice = new Invoice();
        invoice.generateInvoice(booking, taxes, discounts);

        // Include any pre-checkout settled payments net of completed refunds
        SettlementSummary summary = calculateNetSettledPayments(bookingId);
        if (summary.netPaid.compareTo(ZERO) > 0 || summary.hasCompletedRefunds) {
            invoice.reconcileSettlement(summary.netPaid, summary.hasCompletedRefunds);
        }

        return invoice;
    }

    public Invoice getInvoiceById(int invoiceId) {
        if (invoiceId <= 0) {
            throw new IllegalArgumentException("Invoice ID must be positive.");
        }
        return invoiceDAO.findById(invoiceId);
    }

    public Invoice getInvoiceByBookingId(int bookingId) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        return invoiceDAO.findByBookingId(bookingId);
    }

    public List<Invoice> getAllInvoices() {
        return invoiceDAO.findAll();
    }

    public List<Invoice> getInvoicesByStatus(PaymentStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("PaymentStatus cannot be null.");
        }
        return invoiceDAO.findByStatus(status);
    }

    public BigDecimal calculateRemainingBalance(int invoiceId) {
        Invoice invoice = getRequiredInvoice(invoiceId);
        return invoice.calculateRemainingBalance();
    }

    public String getInvoiceDetails(int invoiceId) {
        Invoice invoice = getRequiredInvoice(invoiceId);
        return invoice.getInvoiceDetails();
    }

    private Invoice getRequiredInvoice(int invoiceId) {
        if (invoiceId <= 0) {
            throw new IllegalArgumentException("Invoice ID must be positive.");
        }
        Invoice invoice = invoiceDAO.findById(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice not found with ID: " + invoiceId);
        }
        return invoice;
    }

    private SettlementSummary calculateNetSettledPayments(int bookingId) {
        List<Payment> payments = paymentDAO.findByBookingId(bookingId);
        BigDecimal totalPaid = ZERO;
        BigDecimal totalRefunded = ZERO;
        boolean hasCompletedRefunds = false;

        if (payments != null) {
            for (Payment p : payments) {
                if (p == null) {
                    continue;
                }
                PaymentTransactionStatus txStatus = p.getStatus();
                if (txStatus == PaymentTransactionStatus.PAID
                        || txStatus == PaymentTransactionStatus.PARTIALLY_REFUNDED
                        || txStatus == PaymentTransactionStatus.REFUNDED) {
                    if (p.getAmount() != null) {
                        totalPaid = totalPaid.add(p.getAmount().setScale(2, RoundingMode.HALF_UP));
                    }
                    BigDecimal refundedForPayment = refundDAO.getCumulativeCompletedRefundAmount(p.getPaymentId());
                    if (refundedForPayment != null && refundedForPayment.compareTo(ZERO) > 0) {
                        hasCompletedRefunds = true;
                        totalRefunded = totalRefunded.add(refundedForPayment.setScale(2, RoundingMode.HALF_UP));
                    }
                }
            }
        }

        BigDecimal netPaid = totalPaid.subtract(totalRefunded).setScale(2, RoundingMode.HALF_UP);
        if (netPaid.compareTo(ZERO) < 0) {
            netPaid = ZERO;
        }
        return new SettlementSummary(netPaid, hasCompletedRefunds);
    }

    private static final class SettlementSummary {
        final BigDecimal netPaid;
        final boolean hasCompletedRefunds;

        SettlementSummary(BigDecimal netPaid, boolean hasCompletedRefunds) {
            this.netPaid = netPaid;
            this.hasCompletedRefunds = hasCompletedRefunds;
        }
    }
}
