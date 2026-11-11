package com.hotel.service;

import com.hotel.Idao.IInvoiceDAO;
import com.hotel.Idao.IPaymentDAO;
import com.hotel.Idao.IRefundDAO;
import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;
import com.hotel.model.enums.PaymentTransactionStatus;
import com.hotel.model.enums.RefundStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Business service for permanent Refund records.
 * Enforces cumulative refund caps against original Payment amount,
 * keeps RefundStatus strictly separate from PaymentStatus/PaymentTransactionStatus,
 * and updates Payment and Invoice atomically only on Refund COMPLETED.
 */
public class RefundService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final IRefundDAO refundDAO;
    private final IPaymentDAO paymentDAO;
    private final IInvoiceDAO invoiceDAO;

    public RefundService(IRefundDAO refundDAO,
                         IPaymentDAO paymentDAO,
                         IInvoiceDAO invoiceDAO) {
        this.refundDAO = Objects.requireNonNull(refundDAO, "refundDAO cannot be null.");
        this.paymentDAO = Objects.requireNonNull(paymentDAO, "paymentDAO cannot be null.");
        this.invoiceDAO = Objects.requireNonNull(invoiceDAO, "invoiceDAO cannot be null.");
    }

    /**
     * Creates a Refund record in PENDING status without altering financial balances.
     */
    public synchronized Refund createRefundRequest(int paymentId, BigDecimal amount, String reason) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        BigDecimal scaledAmount = validatePositiveAmount(amount);
        String cleanReason = validateReason(reason);

        Payment payment = getRefundablePayment(paymentId);
        BigDecimal remainingRefundable = calculateRemainingRefundable(payment);
        if (scaledAmount.compareTo(remainingRefundable) > 0) {
            throw new IllegalStateException("Refund amount (" + scaledAmount
                    + ") exceeds remaining refundable amount (" + remainingRefundable + ").");
        }

        Refund refund = new Refund(payment, scaledAmount, cleanReason, LocalDateTime.now());
        refundDAO.save(refund);
        return refund;
    }

    /**
     * Transitions a PENDING Refund to COMPLETED and updates Payment status and
     * Invoice paidAmount/PaymentStatus within a single atomic transaction.
     */
    public synchronized Refund completeRefund(int refundId) {
        if (refundId <= 0) {
            throw new IllegalArgumentException("Refund ID must be positive.");
        }

        Refund refund = refundDAO.findById(refundId);
        if (refund == null) {
            throw new IllegalArgumentException("Refund not found with ID: " + refundId);
        }

        if (refund.getStatus() != RefundStatus.PENDING) {
            throw new IllegalStateException("Only PENDING refunds can be completed (current status: "
                    + refund.getStatus() + ").");
        }

        if (refund.getPayment() == null || refund.getPayment().getPaymentId() <= 0) {
            throw new IllegalStateException("Refund does not reference a valid Payment.");
        }

        Payment payment = getRefundablePayment(refund.getPayment().getPaymentId());
        BigDecimal completedSoFar = safeCumulativeCompleted(payment.getPaymentId());
        BigDecimal refundAmount = refund.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal newTotalRefunded = completedSoFar.add(refundAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal originalPaymentAmount = payment.getAmount().setScale(2, RoundingMode.HALF_UP);

        if (newTotalRefunded.compareTo(originalPaymentAmount) > 0) {
            throw new IllegalStateException("Cumulative completed refunds (" + newTotalRefunded
                    + ") cannot exceed original payment amount (" + originalPaymentAmount + ").");
        }

        refund.processRefund();
        updatePaymentStatusForCumulativeRefund(payment, newTotalRefunded, originalPaymentAmount);
        refund.setPayment(payment);

        Invoice invoice = resolveInvoiceForPayment(payment);
        if (invoice != null) {
            invoice.applyCompletedRefundAmount(refundAmount);
        }

        Refund merged = refundDAO.updateRefundPaymentAndInvoice(refund, payment, invoice);
        return merged != null ? merged : refund;
    }

    /**
     * Transitions a PENDING Refund to FAILED without modifying Payment or Invoice balances.
     */
    public synchronized Refund failRefund(int refundId) {
        if (refundId <= 0) {
            throw new IllegalArgumentException("Refund ID must be positive.");
        }

        Refund refund = refundDAO.findById(refundId);
        if (refund == null) {
            throw new IllegalArgumentException("Refund not found with ID: " + refundId);
        }

        refund.failRefund();
        Refund updated = refundDAO.update(refund);
        return updated != null ? updated : refund;
    }

    /**
     * Creates and immediately completes a Refund within one atomic transaction.
     */
    public synchronized Refund processRefund(int paymentId, BigDecimal amount, String reason) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        BigDecimal scaledAmount = validatePositiveAmount(amount);
        String cleanReason = validateReason(reason);

        Payment payment = getRefundablePayment(paymentId);
        BigDecimal completedSoFar = safeCumulativeCompleted(paymentId);
        BigDecimal newTotalRefunded = completedSoFar.add(scaledAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal originalPaymentAmount = payment.getAmount().setScale(2, RoundingMode.HALF_UP);

        if (newTotalRefunded.compareTo(originalPaymentAmount) > 0) {
            throw new IllegalStateException("Cumulative completed refunds (" + newTotalRefunded
                    + ") cannot exceed original payment amount (" + originalPaymentAmount + ").");
        }

        Refund refund = new Refund(payment, scaledAmount, cleanReason, LocalDateTime.now());
        refund.processRefund();

        updatePaymentStatusForCumulativeRefund(payment, newTotalRefunded, originalPaymentAmount);

        Invoice invoice = resolveInvoiceForPayment(payment);
        if (invoice != null) {
            invoice.applyCompletedRefundAmount(scaledAmount);
        }

        refundDAO.saveRefundUpdatePaymentAndInvoice(refund, payment, invoice);
        return refund;
    }

    public Refund getRefundById(int refundId) {
        if (refundId <= 0) {
            throw new IllegalArgumentException("Refund ID must be positive.");
        }
        return refundDAO.findById(refundId);
    }

    public List<Refund> getAllRefunds() {
        return refundDAO.findAll();
    }

    public List<Refund> getRefundsByPaymentId(int paymentId) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        return refundDAO.findByPaymentId(paymentId);
    }

    public BigDecimal getCumulativeCompletedRefundAmount(int paymentId) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        return safeCumulativeCompleted(paymentId);
    }

    public BigDecimal getRemainingRefundableAmount(int paymentId) {
        if (paymentId <= 0) {
            throw new IllegalArgumentException("Payment ID must be positive.");
        }
        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        if (payment.getStatus() == PaymentTransactionStatus.PENDING
                || payment.getStatus() == PaymentTransactionStatus.FAILED
                || payment.getStatus() == PaymentTransactionStatus.REFUNDED) {
            return ZERO;
        }
        return calculateRemainingRefundable(payment);
    }

    public String getRefundDetails(int refundId) {
        if (refundId <= 0) {
            throw new IllegalArgumentException("Refund ID must be positive.");
        }
        Refund refund = refundDAO.findById(refundId);
        if (refund == null) {
            throw new IllegalArgumentException("Refund not found with ID: " + refundId);
        }
        return refund.getRefundDetails();
    }

    private Payment getRefundablePayment(int paymentId) {
        Payment payment = paymentDAO.findById(paymentId);
        if (payment == null) {
            throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
        }
        if (payment.getStatus() != PaymentTransactionStatus.PAID
                && payment.getStatus() != PaymentTransactionStatus.PARTIALLY_REFUNDED) {
            throw new IllegalStateException("Payment ID " + paymentId
                    + " cannot be refunded in status: " + payment.getStatus());
        }
        return payment;
    }

    private BigDecimal calculateRemainingRefundable(Payment payment) {
        BigDecimal completed = safeCumulativeCompleted(payment.getPaymentId());
        BigDecimal remaining = payment.getAmount().setScale(2, RoundingMode.HALF_UP)
                .subtract(completed)
                .setScale(2, RoundingMode.HALF_UP);
        return remaining.compareTo(ZERO) < 0 ? ZERO : remaining;
    }

    private BigDecimal safeCumulativeCompleted(int paymentId) {
        BigDecimal sum = refundDAO.getCumulativeCompletedRefundAmount(paymentId);
        return sum != null ? sum.setScale(2, RoundingMode.HALF_UP) : ZERO;
    }

    private void updatePaymentStatusForCumulativeRefund(Payment payment,
                                                        BigDecimal totalRefunded,
                                                        BigDecimal originalPaymentAmount) {
        if (totalRefunded.compareTo(originalPaymentAmount) == 0) {
            payment.setStatus(PaymentTransactionStatus.REFUNDED);
        } else {
            payment.setStatus(PaymentTransactionStatus.PARTIALLY_REFUNDED);
        }
    }

    private Invoice resolveInvoiceForPayment(Payment payment) {
        if (payment.getBooking() == null || payment.getBooking().getBookingId() <= 0) {
            return null;
        }
        return invoiceDAO.findByBookingId(payment.getBooking().getBookingId());
    }

    private BigDecimal validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be greater than zero.");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be at least 0.01.");
        }
        return scaled;
    }

    private String validateReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Refund reason cannot be null or blank.");
        }
        return reason.trim();
    }
}
