package com.hotel.service;

import com.hotel.Idao.IBookingDAO;
import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingPackage;
import com.hotel.model.BookingRoom;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.enums.BookingStatus;
import com.hotel.model.enums.PaymentMethod;
import com.hotel.model.enums.PaymentTransactionStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * Business service for Payment recording, external card confirmation,
 * overpayment prevention, optional transaction-reference idempotency,
 * and atomic Invoice settlement updates.
 */
public class PaymentService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final IPaymentDAO paymentDAO;
    private final IBookingDAO bookingDAO;
    private final IInvoiceDAO invoiceDAO;
    private final IRefundDAO refundDAO;

    public PaymentService(IPaymentDAO paymentDAO,
                          IBookingDAO bookingDAO,
                          IInvoiceDAO invoiceDAO,
                          IRefundDAO refundDAO) {
        this.paymentDAO = Objects.requireNonNull(paymentDAO, "paymentDAO cannot be null.");
        this.bookingDAO = Objects.requireNonNull(bookingDAO, "bookingDAO cannot be null.");
        this.invoiceDAO = Objects.requireNonNull(invoiceDAO, "invoiceDAO cannot be null.");
        this.refundDAO = Objects.requireNonNull(refundDAO, "refundDAO cannot be null.");
    }

    public Payment recordPayment(int bookingId, BigDecimal amount, PaymentMethod method) {
        return recordPayment(bookingId, amount, method, null);
    }

    /**
     * Records a payment for a booking.
     * CASH becomes PAID immediately and settles Invoice atomically if an Invoice exists.
     * CREDIT_CARD and DEBIT_CARD remain PENDING until confirmCardPayment is called.
     * Overpayments are rejected; duplicate non-blank transactionReference values are rejected.
     */
    public synchronized Payment recordPayment(int bookingId, BigDecimal amount, PaymentMethod method, String transactionReference) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        if (method == null) {
            throw new IllegalArgumentException("Payment method cannot be null.");
        }
        BigDecimal scaledAmount = validatePositiveAmount(amount);

        String normalizedRef = normalizeReference(transactionReference);
        if (normalizedRef != null && paymentDAO.findByTransactionReference(normalizedRef) != null) {
            throw new IllegalStateException("Duplicate payment detected for transaction reference: " + normalizedRef);
        }

        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            throw new IllegalArgumentException("Booking not found with ID: " + bookingId);
        }

        if (booking.getBookingStatus() == BookingStatus.CANCELLED
                || booking.getBookingStatus() == BookingStatus.PENDING) {
            throw new IllegalStateException("Payments can only be recorded for CONFIRMED or COMPLETED bookings.");
        }

        Invoice invoice = invoiceDAO.findByBookingId(bookingId);
        BigDecimal remainingBalance = resolveRemainingBalance(booking, invoice);
        if (scaledAmount.compareTo(remainingBalance) > 0) {
            throw new IllegalStateException("Payment amount (" + scaledAmount
                    + ") exceeds remaining balance (" + remainingBalance + ").");
        }

        Payment payment = new Payment(booking, scaledAmount, method, normalizedRef, LocalDateTime.now());
        payment.recordPayment();

        if (method == PaymentMethod.CASH) {
            if (invoice != null) {
                invoice.applyPaymentAmount(scaledAmount);
                paymentDAO.savePaymentAndUpdateInvoice(payment, invoice);
            } else {
                paymentDAO.save(payment);
            }
        } else {
            // Card payment stays PENDING and does NOT alter Invoice.paidAmount until external confirmation
            paymentDAO.save(payment);
        }

        return payment;
    }

    /**
     * Applies external card payment confirmation outcome to a PENDING card payment.
     * On success, re-verifies remaining balance before settling Invoice atomically.
     */
    public synchronized Payment confirmCardPayment(int paymentId, boolean succeeded) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }

        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }

        if (payment.getMethod() != PaymentMethod.CREDIT_CARD
                && payment.getMethod() != PaymentMethod.DEBIT_CARD) {
            throw new IllegalStateException("Only card payments require external confirmation.");
        }

        if (payment.getStatus() != PaymentTransactionStatus.PENDING) {
            throw new IllegalStateException("Only PENDING card payments can be confirmed (current status: "
                    + payment.getStatus() + ").");
        }

        if (!succeeded) {
            payment.setStatus(PaymentTransactionStatus.FAILED);
            Payment updated = paymentDAO.update(payment);
            return updated != null ? updated : payment;
        }

        Booking booking = payment.getBooking();
        if (booking == null || booking.getBookingId() <= 0) {
            throw new IllegalStateException("Payment is not linked to a valid Booking.");
        }

        Booking authoritativeBooking = bookingDAO.findById(booking.getBookingId());
        if (authoritativeBooking == null) {
            throw new IllegalStateException("Associated Booking not found with ID: " + booking.getBookingId());
        }
        if (authoritativeBooking.getBookingStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Cannot confirm payment for a CANCELLED booking.");
        }
        payment.setBooking(authoritativeBooking);

        Invoice invoice = invoiceDAO.findByBookingId(authoritativeBooking.getBookingId());
        BigDecimal remainingBalance = resolveRemainingBalance(authoritativeBooking, invoice);
        BigDecimal scaledAmount = payment.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (scaledAmount.compareTo(remainingBalance) > 0) {
            throw new IllegalStateException("Cannot confirm card payment: amount (" + scaledAmount
                    + ") exceeds remaining balance (" + remainingBalance + ").");
        }

        payment.setStatus(PaymentTransactionStatus.PAID);
        if (invoice != null) {
            invoice.applyPaymentAmount(scaledAmount);
            Payment merged = paymentDAO.updatePaymentAndUpdateInvoice(payment, invoice);
            return merged != null ? merged : payment;
        } else {
            Payment updated = paymentDAO.update(payment);
            return updated != null ? updated : payment;
        }
    }

    public Payment getPaymentById(int paymentId) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        return paymentDAO.findById(paymentId);
    }

    public List<Payment> getAllPayments() {
        return paymentDAO.findAll();
    }

    public List<Payment> getPaymentsByBookingId(int bookingId) {
        if (bookingId <= 0) {
            throw new IllegalArgumentException("Booking ID must be positive.");
        }
        return paymentDAO.findByBookingId(bookingId);
    }

    public List<Payment> getPaymentsByStatus(PaymentTransactionStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("PaymentTransactionStatus cannot be null.");
        }
        return paymentDAO.findByStatus(status);
    }

    public List<Payment> getPaymentsByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start and end timestamps cannot be null.");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }
        return paymentDAO.findByDateRange(startDate, endDate);
    }

    public String getReceiptDetails(int paymentId) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        return payment.getReceiptDetails();
    }

    private BigDecimal resolveRemainingBalance(Booking booking, Invoice invoice) {
        if (invoice != null) {
            return invoice.calculateRemainingBalance();
        }
        BigDecimal bookingTotal = resolveBookingTotal(booking);
        BigDecimal netPaid = calculateNetSettledPaid(booking.getBookingId());
        BigDecimal remaining = bookingTotal.subtract(netPaid).setScale(2, RoundingMode.HALF_UP);
        return remaining.compareTo(ZERO) < 0 ? ZERO : remaining;
    }

    private BigDecimal resolveBookingTotal(Booking booking) {
        if (booking.getTotalAmount() != null) {
            return booking.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal total = ZERO;
        if (booking.getCheckInDate() != null && booking.getCheckOutDate() != null
                && booking.getCheckOutDate().isAfter(booking.getCheckInDate())) {
            long nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
            if (booking.getBookingRooms() != null) {
                for (BookingRoom br : booking.getBookingRooms()) {
                    if (br != null && br.getRoomRate() != null) {
                        total = total.add(br.getRoomRate().multiply(BigDecimal.valueOf(nights)));
                    }
                }
            }
        }
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp != null) {
                    total = total.add(bp.calculatePackageCost());
                }
            }
        }
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs != null) {
                    total = total.add(bs.calculateSubtotal());
                }
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateNetSettledPaid(int bookingId) {
        List<Payment> existingPayments = paymentDAO.findByBookingId(bookingId);
        BigDecimal totalPaid = ZERO;
        BigDecimal totalRefunded = ZERO;
        if (existingPayments != null) {
            for (Payment p : existingPayments) {
                if (p == null) {
                    continue;
                }
                PaymentTransactionStatus s = p.getStatus();
                if (s == PaymentTransactionStatus.PAID
                        || s == PaymentTransactionStatus.PARTIALLY_REFUNDED
                        || s == PaymentTransactionStatus.REFUNDED) {
                    if (p.getAmount() != null) {
                        totalPaid = totalPaid.add(p.getAmount().setScale(2, RoundingMode.HALF_UP));
                    }
                    BigDecimal refunded = refundDAO.getCumulativeCompletedRefundAmount(p.getPaymentId());
                    if (refunded != null) {
                        totalRefunded = totalRefunded.add(refunded.setScale(2, RoundingMode.HALF_UP));
                    }
                }
            }
        }
        return totalPaid.subtract(totalRefunded).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be at least 0.01.");
        }
        return scaled;
    }

    private String normalizeReference(String transactionReference) {
        if (transactionReference == null || transactionReference.trim().isEmpty()) {
            return null;
        }
        return transactionReference.trim();
    }
}
