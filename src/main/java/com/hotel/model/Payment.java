package com.hotel.model;

import com.hotel.model.enums.PaymentMethod;
import com.hotel.model.enums.PaymentTransactionStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a permanent financial Payment transaction associated with a Booking.
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private int paymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentTransactionStatus status = PaymentTransactionStatus.PENDING;

    @Column(name = "transaction_reference", nullable = true, unique = true, length = 100)
    private String transactionReference;

    @OneToMany(mappedBy = "payment", fetch = FetchType.LAZY)
    private List<Refund> refunds = new ArrayList<>();

    public Payment() {
    }

    public Payment(Booking booking, BigDecimal amount, PaymentMethod method) {
        this(booking, amount, method, null, LocalDateTime.now());
    }

    public Payment(Booking booking, BigDecimal amount, PaymentMethod method, String transactionReference) {
        this(booking, amount, method, transactionReference, LocalDateTime.now());
    }

    public Payment(Booking booking, BigDecimal amount, PaymentMethod method,
                   String transactionReference, LocalDateTime paymentDate) {
        this.booking = Objects.requireNonNull(booking, "Booking cannot be null.");
        setAmount(amount);
        this.method = Objects.requireNonNull(method, "Payment method cannot be null.");
        setTransactionReference(transactionReference);
        this.paymentDate = paymentDate != null ? paymentDate : LocalDateTime.now();
        this.status = (method == PaymentMethod.CASH)
                ? PaymentTransactionStatus.PAID
                : PaymentTransactionStatus.PENDING;
    }

    // ================= UML Domain Methods =================

    public void recordPayment() {
        if (booking == null) {
            throw new IllegalStateException("Booking cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Payment amount must be greater than zero.");
        }
        if (method == null) {
            throw new IllegalStateException("Payment method cannot be null.");
        }
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        if (this.paymentDate == null) {
            this.paymentDate = LocalDateTime.now();
        }
        this.status = (method == PaymentMethod.CASH)
                ? PaymentTransactionStatus.PAID
                : PaymentTransactionStatus.PENDING;
    }

    /**
     * Domain-level status update helper when a refund of the specified amount is completed.
     * Cumulative validation across persisted refunds is enforced by RefundService.
     */
    public void refund(BigDecimal refundAmount) {
        if (refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be greater than zero.");
        }
        if (status != PaymentTransactionStatus.PAID && status != PaymentTransactionStatus.PARTIALLY_REFUNDED) {
            throw new IllegalStateException("Only PAID or PARTIALLY_REFUNDED payments can be refunded.");
        }
        BigDecimal scaledRefund = refundAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = this.amount.setScale(2, RoundingMode.HALF_UP);
        if (scaledRefund.compareTo(totalAmount) > 0) {
            throw new IllegalStateException("Refund amount exceeds original payment amount.");
        }
        this.status = (scaledRefund.compareTo(totalAmount) == 0)
                ? PaymentTransactionStatus.REFUNDED
                : PaymentTransactionStatus.PARTIALLY_REFUNDED;
    }

    public String getReceiptDetails() {
        return String.format(
                "Payment Receipt #%d | Booking #%s | Amount: %s | Method: %s | Status: %s | Date: %s | Ref: %s",
                paymentId,
                booking != null ? String.valueOf(booking.getBookingId()) : "N/A",
                amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : "0.00",
                method,
                status,
                paymentDate,
                transactionReference != null ? transactionReference : "N/A"
        );
    }

    // ================= Getters and Setters =================

    public int getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(int paymentId) {
        this.paymentId = paymentId;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Payment amount cannot be null.");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        this.amount = scaled;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public void setMethod(PaymentMethod method) {
        this.method = method;
    }

    public PaymentMethod getPaymentMethod() {
        return method;
    }

    public void setPaymentMethod(PaymentMethod method) {
        this.method = method;
    }

    public PaymentTransactionStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentTransactionStatus status) {
        this.status = status;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        if (transactionReference == null || transactionReference.trim().isEmpty()) {
            this.transactionReference = null;
        } else {
            this.transactionReference = transactionReference.trim();
        }
    }

    public List<Refund> getRefunds() {
        return refunds;
    }

    public void setRefunds(List<Refund> refunds) {
        this.refunds = refunds != null ? refunds : new ArrayList<>();
    }

    @Override
    public String toString() {
        return "Payment{" +
                "paymentId=" + paymentId +
                ", bookingId=" + (booking != null ? booking.getBookingId() : null) +
                ", amount=" + amount +
                ", method=" + method +
                ", status=" + status +
                '}';
    }
}
