package com.hotel.model;

import com.hotel.model.enums.PaymentStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a financial invoice issued for a hotel booking/stay.
 * Tracks all monetary details including subtotal, discounts, taxes, payments, and balance.
 * All financial calculations use BigDecimal with 2-decimal-place precision.
 */
@Entity
@Table(name = "Invoices")
public class Invoice {

    private static final int MONEY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int invoiceId;

    @Column(nullable = false, unique = true, length = 50)
    private String invoiceNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stay_id")
    private Stay stay;

    @Column(nullable = false)
    private LocalDate issueDate;

    private LocalDate dueDate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(precision = 5, scale = 2)
    private BigDecimal discountPercentage = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(precision = 10, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(precision = 5, scale = 2)
    private BigDecimal taxRate = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(precision = 10, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal remainingBalance = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus invoiceStatus = PaymentStatus.PENDING;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Payment> payments = new ArrayList<>();

    @Column(length = 500)
    private String notes;

    // Default Constructor
    public Invoice() {
    }

    // Parameterized Constructor
    public Invoice(String invoiceNumber, Booking booking, LocalDate issueDate,
                   BigDecimal subtotal) {
        if (invoiceNumber == null || invoiceNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Invoice number cannot be null or empty.");
        }
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (issueDate == null) {
            throw new IllegalArgumentException("Issue date cannot be null.");
        }
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal cannot be null or negative.");
        }
        this.invoiceNumber = invoiceNumber;
        this.booking = booking;
        this.issueDate = issueDate;
        this.subtotal = subtotal.setScale(MONEY_SCALE, ROUNDING);
    }

    // ==================== Getters and Setters ====================

    public int getInvoiceId() {
        return invoiceId;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Stay getStay() {
        return stay;
    }

    public void setStay(Stay stay) {
        this.stay = stay;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        if (subtotal != null && subtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal cannot be negative.");
        }
        this.subtotal = subtotal != null ? subtotal.setScale(MONEY_SCALE, ROUNDING) : BigDecimal.ZERO;
    }

    public BigDecimal getDiscountPercentage() {
        return discountPercentage;
    }

    public void setDiscountPercentage(BigDecimal discountPercentage) {
        if (discountPercentage != null) {
            if (discountPercentage.compareTo(BigDecimal.ZERO) < 0
                    || discountPercentage.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException(
                        "Discount percentage must be between 0 and 100.");
            }
        }
        this.discountPercentage = discountPercentage != null
                ? discountPercentage.setScale(MONEY_SCALE, ROUNDING)
                : BigDecimal.ZERO;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        if (discountAmount != null && discountAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Discount amount cannot be negative.");
        }
        this.discountAmount = discountAmount != null
                ? discountAmount.setScale(MONEY_SCALE, ROUNDING)
                : BigDecimal.ZERO;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        if (taxRate != null) {
            if (taxRate.compareTo(BigDecimal.ZERO) < 0
                    || taxRate.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new IllegalArgumentException("Tax rate must be between 0 and 100.");
            }
        }
        this.taxRate = taxRate != null
                ? taxRate.setScale(MONEY_SCALE, ROUNDING)
                : BigDecimal.ZERO;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount != null
                ? paidAmount.setScale(MONEY_SCALE, ROUNDING)
                : BigDecimal.ZERO;
    }

    public BigDecimal getRemainingBalance() {
        return remainingBalance;
    }

    public PaymentStatus getInvoiceStatus() {
        return invoiceStatus;
    }

    public void setInvoiceStatus(PaymentStatus invoiceStatus) {
        this.invoiceStatus = invoiceStatus;
    }

    public List<Payment> getPayments() {
        return payments;
    }

    public void setPayments(List<Payment> payments) {
        this.payments = payments;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    // ==================== Financial Calculation Methods ====================

    /**
     * Recalculates all derived financial fields based on current subtotal,
     * discount percentage, discount amount, tax rate, and paid amount.
     * This is the single source of truth for all financial calculations.
     *
     * Calculation order:
     * 1. discountAmount = subtotal * (discountPercentage / 100)
     * 2. afterDiscount  = subtotal - discountAmount
     * 3. taxAmount      = afterDiscount * (taxRate / 100)
     * 4. totalAmount    = afterDiscount + taxAmount
     * 5. remainingBalance = totalAmount - paidAmount
     */
    public void recalculate() {
        BigDecimal sub = this.subtotal != null ? this.subtotal : BigDecimal.ZERO;
        BigDecimal discPct = this.discountPercentage != null ? this.discountPercentage : BigDecimal.ZERO;
        BigDecimal tRate = this.taxRate != null ? this.taxRate : BigDecimal.ZERO;
        BigDecimal paid = this.paidAmount != null ? this.paidAmount : BigDecimal.ZERO;

        // Step 1: Calculate discount amount from percentage
        this.discountAmount = sub.multiply(discPct)
                .divide(BigDecimal.valueOf(100), MONEY_SCALE, ROUNDING);

        // Step 2: Subtotal after discount
        BigDecimal afterDiscount = sub.subtract(this.discountAmount);
        if (afterDiscount.compareTo(BigDecimal.ZERO) < 0) {
            afterDiscount = BigDecimal.ZERO;
        }

        // Step 3: Calculate tax
        this.taxAmount = afterDiscount.multiply(tRate)
                .divide(BigDecimal.valueOf(100), MONEY_SCALE, ROUNDING);

        // Step 4: Total
        this.totalAmount = afterDiscount.add(this.taxAmount)
                .setScale(MONEY_SCALE, ROUNDING);

        // Step 5: Remaining balance
        this.remainingBalance = this.totalAmount.subtract(paid)
                .setScale(MONEY_SCALE, ROUNDING);

        // Update invoice status based on payment state
        updateStatusFromBalance();
    }

    /**
     * Updates the invoice status based on the remaining balance.
     */
    private void updateStatusFromBalance() {
        if (this.invoiceStatus == PaymentStatus.CANCELLED) {
            return; // Do not change cancelled invoices
        }
        if (this.remainingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            this.invoiceStatus = PaymentStatus.COMPLETED;
        } else if (this.paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            this.invoiceStatus = PaymentStatus.PENDING; // Partially paid
        } else {
            this.invoiceStatus = PaymentStatus.PENDING;
        }
    }

    /**
     * Registers a completed payment amount on this invoice.
     * Updates paidAmount and recalculates remaining balance.
     */
    public void registerPayment(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive.");
        }
        BigDecimal newPaid = this.paidAmount.add(amount).setScale(MONEY_SCALE, ROUNDING);
        if (newPaid.compareTo(this.totalAmount) > 0) {
            throw new IllegalStateException(
                    "Payment would exceed the total amount. Outstanding balance: "
                            + this.remainingBalance);
        }
        this.paidAmount = newPaid;
        this.remainingBalance = this.totalAmount.subtract(this.paidAmount)
                .setScale(MONEY_SCALE, ROUNDING);
        updateStatusFromBalance();
    }

    /**
     * Registers a completed refund, reducing the paid amount.
     */
    public void registerRefund(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive.");
        }
        if (amount.compareTo(this.paidAmount) > 0) {
            throw new IllegalStateException(
                    "Refund amount exceeds the paid amount.");
        }
        this.paidAmount = this.paidAmount.subtract(amount).setScale(MONEY_SCALE, ROUNDING);
        this.remainingBalance = this.totalAmount.subtract(this.paidAmount)
                .setScale(MONEY_SCALE, ROUNDING);
        updateStatusFromBalance();
    }
}
