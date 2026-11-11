package com.hotel.model;

import com.hotel.model.enums.RefundStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a permanent Refund record against an existing Payment.
 * Uses RefundStatus strictly for refund lifecycle tracking.
 */
@Entity
@Table(name = "refunds")
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refund_id")
    private int refundId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "refund_date", nullable = false)
    private LocalDateTime refundDate;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RefundStatus status = RefundStatus.PENDING;

    public Refund() {
    }

    public Refund(Payment payment, BigDecimal amount, String reason) {
        this(payment, amount, reason, LocalDateTime.now());
    }

    public Refund(Payment payment, BigDecimal amount, String reason, LocalDateTime refundDate) {
        this.payment = Objects.requireNonNull(payment, "Payment cannot be null.");
        setAmount(amount);
        setReason(reason);
        this.refundDate = refundDate != null ? refundDate : LocalDateTime.now();
        this.status = RefundStatus.PENDING;
    }

    // ================= UML Domain Methods =================

    public void processRefund() {
        if (this.status != RefundStatus.PENDING) {
            throw new IllegalStateException("Only PENDING refunds can transition to COMPLETED.");
        }
        if (this.refundDate == null) {
            this.refundDate = LocalDateTime.now();
        }
        this.status = RefundStatus.COMPLETED;
    }

    public void failRefund() {
        if (this.status != RefundStatus.PENDING) {
            throw new IllegalStateException("Only PENDING refunds can transition to FAILED.");
        }
        this.status = RefundStatus.FAILED;
    }

    public String getRefundDetails() {
        return String.format(
                "Refund #%d | Payment #%s | Amount: %s | Status: %s | Date: %s | Reason: %s",
                refundId,
                payment != null ? String.valueOf(payment.getPaymentId()) : "N/A",
                amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : "0.00",
                status,
                refundDate,
                reason
        );
    }

    // ================= Getters and Setters =================

    public int getRefundId() {
        return refundId;
    }

    public void setRefundId(int refundId) {
        this.refundId = refundId;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Refund amount cannot be null.");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be greater than zero.");
        }
        this.amount = scaled;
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
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Refund reason cannot be null or blank.");
        }
        this.reason = reason.trim();
    }

    public RefundStatus getStatus() {
        return status;
    }

    public void setStatus(RefundStatus status) {
        this.status = status != null ? status : RefundStatus.PENDING;
    }

    @Override
    public String toString() {
        return "Refund{" +
                "refundId=" + refundId +
                ", paymentId=" + (payment != null ? payment.getPaymentId() : null) +
                ", amount=" + amount +
                ", status=" + status +
                '}';
    }
}
