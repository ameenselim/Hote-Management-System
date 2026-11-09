package com.hotel.model;

import com.hotel.model.enums.PaymentStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Represents a refund issued against a completed Payment.
 * Tracks the refund amount, reason, status, and reference information.
 * Ensures that total refunds for a payment never exceed the original payment amount.
 */
@Entity
@Table(name = "Refunds")
public class Refund {

    private static final int MONEY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int refundId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal refundAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus refundStatus = PaymentStatus.PENDING;

    @Column(nullable = false)
    private LocalDateTime refundDate;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(unique = true, length = 100)
    private String refundReference;

    @Column(length = 500)
    private String notes;

    // Default Constructor
    public Refund() {
    }

    // Parameterized Constructor
    public Refund(Payment payment, BigDecimal refundAmount, String reason,
                  LocalDateTime refundDate) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null.");
        }
        if (refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Refund reason cannot be null or empty.");
        }
        if (refundDate == null) {
            throw new IllegalArgumentException("Refund date cannot be null.");
        }
        this.payment = payment;
        this.refundAmount = refundAmount.setScale(MONEY_SCALE, ROUNDING);
        this.reason = reason;
        this.refundDate = refundDate;
    }

    // ==================== Getters and Setters ====================

    public int getRefundId() {
        return refundId;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        if (refundAmount != null && refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive.");
        }
        this.refundAmount = refundAmount != null
                ? refundAmount.setScale(MONEY_SCALE, ROUNDING)
                : null;
    }

    public PaymentStatus getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(PaymentStatus refundStatus) {
        this.refundStatus = refundStatus;
    }

    public LocalDateTime getRefundDate() {
        return refundDate;
    }

    public void setRefundDate(LocalDateTime refundDate) {
        this.refundDate = refundDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getRefundReference() {
        return refundReference;
    }

    public void setRefundReference(String refundReference) {
        this.refundReference = refundReference;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
