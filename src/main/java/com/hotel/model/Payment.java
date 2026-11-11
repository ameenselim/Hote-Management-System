package com.hotel.model;

import com.hotel.model.enums.PaymentMethod;
import com.hotel.model.enums.PaymentStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a payment transaction against an Invoice.
 * Multiple payments can be made against a single invoice (partial payments).
 * Each payment records its method, amount, status, and transaction reference.
 */
@Entity
@Table(name = "Payments")
public class Payment {

    private static final int MONEY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int paymentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(nullable = false)
    private LocalDateTime paymentDate;

    @Column(unique = true, length = 100)
    private String transactionReference;

    @Column(length = 500)
    private String notes;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Refund> refunds = new ArrayList<>();

    // Default Constructor
    public Payment() {
    }

    // Parameterized Constructor
    public Payment(Invoice invoice, BigDecimal amount, PaymentMethod paymentMethod,
                   LocalDateTime paymentDate) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice cannot be null.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive.");
        }
        if (paymentMethod == null) {
            throw new IllegalArgumentException("Payment method cannot be null.");
        }
        if (paymentDate == null) {
            throw new IllegalArgumentException("Payment date cannot be null.");
        }
        this.invoice = invoice;
        this.amount = amount.setScale(MONEY_SCALE, ROUNDING);
        this.paymentMethod = paymentMethod;
        this.paymentDate = paymentDate;
    }

    // ==================== Getters and Setters ====================

    public int getPaymentId() {
        return paymentId;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive.");
        }
        this.amount = amount != null ? amount.setScale(MONEY_SCALE, ROUNDING) : null;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<Refund> getRefunds() {
        return refunds;
    }

    public void setRefunds(List<Refund> refunds) {
        this.refunds = refunds;
    }

    // ==================== Business Methods ====================

    /**
     * Calculates the total amount successfully refunded against this payment.
     * Only counts refunds with COMPLETED status.
     */
    public BigDecimal getTotalRefunded() {
        if (refunds == null || refunds.isEmpty()) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);
        }
        return refunds.stream()
                .filter(r -> r.getRefundStatus() == PaymentStatus.COMPLETED)
                .map(Refund::getRefundAmount)
                .reduce(BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING), BigDecimal::add)
                .setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Calculates the maximum amount that can still be refunded from this payment.
     * Only considers this payment if its status is COMPLETED.
     */
    public BigDecimal getRefundableAmount() {
        if (this.paymentStatus != PaymentStatus.COMPLETED) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);
        }
        BigDecimal refundable = this.amount.subtract(getTotalRefunded());
        return refundable.compareTo(BigDecimal.ZERO) > 0
                ? refundable.setScale(MONEY_SCALE, ROUNDING)
                : BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Checks if the payment has been fully refunded.
     */
    public boolean isFullyRefunded() {
        return this.paymentStatus == PaymentStatus.COMPLETED
                && getTotalRefunded().compareTo(this.amount) >= 0;
    }
}
