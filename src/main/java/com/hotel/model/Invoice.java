package com.hotel.model;

import com.hotel.model.enums.PaymentStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Permanent financial snapshot issued once at final checkout for a Booking.
 * Original charge fields are immutable once issued; only settlement state
 * (paidAmount and PaymentStatus) reflects valid payments and completed refunds.
 */
@Entity
@Table(name = "invoices")
public class Invoice {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private int invoiceId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "room_charges", nullable = false, precision = 10, scale = 2)
    private BigDecimal roomCharges = ZERO;

    @Column(name = "package_charges", nullable = false, precision = 10, scale = 2)
    private BigDecimal packageCharges = ZERO;

    @Column(name = "service_charges", nullable = false, precision = 10, scale = 2)
    private BigDecimal serviceCharges = ZERO;

    @Column(name = "taxes", nullable = false, precision = 10, scale = 2)
    private BigDecimal taxes = ZERO;

    @Column(name = "discounts", nullable = false, precision = 10, scale = 2)
    private BigDecimal discounts = ZERO;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = ZERO;

    @Column(name = "paid_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal paidAmount = ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "issued_date", nullable = false)
    private LocalDateTime issuedDate;

    @Transient
    private boolean issued = false;

    public Invoice() {
    }

    @PostLoad
    private void onPostLoad() {
        this.issued = true;
    }

    // ================= Domain Methods =================

    public void generateInvoice(Booking booking) {
        generateInvoice(booking, ZERO, ZERO);
    }

    /**
     * Generates and freezes the immutable financial snapshot from Booking associations.
     * Taxes and discounts default to 0.00 when null.
     */
    public void generateInvoice(Booking booking, BigDecimal taxes, BigDecimal discounts) {
        ensureNotIssued();
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null
                || !booking.getCheckOutDate().isAfter(booking.getCheckInDate())) {
            throw new IllegalArgumentException("Booking must have valid check-in and check-out dates.");
        }

        BigDecimal resolvedTaxes = normalizeNonNegative(taxes, "Taxes");
        BigDecimal resolvedDiscounts = normalizeNonNegative(discounts, "Discounts");

        long nights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());

        BigDecimal computedRoomCharges = ZERO;
        if (booking.getBookingRooms() != null) {
            for (BookingRoom br : booking.getBookingRooms()) {
                if (br == null) {
                    continue;
                }
                BigDecimal roomCost = (br.getBooking() != null)
                        ? br.calculateRoomCost()
                        : br.getRoomRate().multiply(BigDecimal.valueOf(nights));
                computedRoomCharges = computedRoomCharges.add(scale(roomCost));
            }
        }

        BigDecimal computedPackageCharges = ZERO;
        if (booking.getBookingPackages() != null) {
            for (BookingPackage bp : booking.getBookingPackages()) {
                if (bp != null) {
                    computedPackageCharges = computedPackageCharges.add(scale(bp.calculatePackageCost()));
                }
            }
        }

        BigDecimal computedServiceCharges = ZERO;
        if (booking.getBookingServices() != null) {
            for (com.hotel.model.BookingService bs : booking.getBookingServices()) {
                if (bs != null) {
                    computedServiceCharges = computedServiceCharges.add(scale(bs.calculateSubtotal()));
                }
            }
        }

        computedRoomCharges = scale(computedRoomCharges);
        computedPackageCharges = scale(computedPackageCharges);
        computedServiceCharges = scale(computedServiceCharges);

        BigDecimal subtotalWithTaxes = computedRoomCharges
                .add(computedPackageCharges)
                .add(computedServiceCharges)
                .add(resolvedTaxes);

        if (resolvedDiscounts.compareTo(subtotalWithTaxes) > 0) {
            throw new IllegalArgumentException("Discounts cannot exceed subtotal plus taxes.");
        }

        this.booking = booking;
        this.roomCharges = computedRoomCharges;
        this.packageCharges = computedPackageCharges;
        this.serviceCharges = computedServiceCharges;
        this.taxes = resolvedTaxes;
        this.discounts = resolvedDiscounts;
        this.totalAmount = scale(subtotalWithTaxes.subtract(resolvedDiscounts));
        this.paidAmount = ZERO;
        this.status = (this.totalAmount.compareTo(ZERO) == 0) ? PaymentStatus.PAID : PaymentStatus.PENDING;
        this.issuedDate = LocalDateTime.now();
        this.issued = true;
    }

    /**
     * Marks a manually constructed invoice as issued and locks original charges.
     */
    public void markIssued() {
        if (this.issuedDate == null) {
            this.issuedDate = LocalDateTime.now();
        }
        this.roomCharges = scaleOrZero(this.roomCharges);
        this.packageCharges = scaleOrZero(this.packageCharges);
        this.serviceCharges = scaleOrZero(this.serviceCharges);
        this.taxes = scaleOrZero(this.taxes);
        this.discounts = scaleOrZero(this.discounts);
        this.totalAmount = scaleOrZero(this.totalAmount);
        this.paidAmount = scaleOrZero(this.paidAmount);
        if (this.status == null) {
            this.status = PaymentStatus.PENDING;
        }
        this.issued = true;
    }

    public boolean isIssued() {
        return issued;
    }

    public BigDecimal calculateRemainingBalance() {
        return scale(scaleOrZero(totalAmount).subtract(scaleOrZero(paidAmount)));
    }

    /**
     * Updates invoice settlement with a confirmed/paid payment amount without mutating issued charges.
     */
    public void applyPaymentAmount(BigDecimal paymentAmount) {
        if (paymentAmount == null) {
            throw new IllegalArgumentException("Payment amount cannot be null.");
        }
        BigDecimal scaled = scale(paymentAmount);
        if (scaled.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        BigDecimal remaining = calculateRemainingBalance();
        if (scaled.compareTo(remaining) > 0) {
            throw new IllegalStateException("Payment amount (" + scaled + ") exceeds remaining invoice balance (" + remaining + ").");
        }
        this.paidAmount = scale(scaleOrZero(this.paidAmount).add(scaled));
        updateSettlementStatus(false);
    }

    /**
     * Reduces invoice paidAmount after a refund transitions to COMPLETED.
     */
    public void applyCompletedRefundAmount(BigDecimal refundAmount) {
        if (refundAmount == null) {
            throw new IllegalArgumentException("Refund amount cannot be null.");
        }
        BigDecimal scaled = scale(refundAmount);
        if (scaled.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be greater than zero.");
        }
        BigDecimal currentPaid = scaleOrZero(this.paidAmount);
        if (scaled.compareTo(currentPaid) > 0) {
            throw new IllegalStateException("Refund amount (" + scaled + ") exceeds settled paid amount (" + currentPaid + ").");
        }
        this.paidAmount = scale(currentPaid.subtract(scaled));
        updateSettlementStatus(true);
    }

    /**
     * Reconciles paidAmount from net settled payments minus completed refunds.
     */
    public void reconcileSettlement(BigDecimal netSettledPaid, boolean hasCompletedRefunds) {
        BigDecimal resolvedPaid = normalizeNonNegative(netSettledPaid, "Net paid amount");
        BigDecimal total = scaleOrZero(this.totalAmount);
        if (resolvedPaid.compareTo(total) > 0) {
            throw new IllegalStateException("Settled payments cannot exceed invoice total.");
        }
        this.paidAmount = resolvedPaid;
        updateSettlementStatus(hasCompletedRefunds);
    }

    private void updateSettlementStatus(boolean hasCompletedRefunds) {
        BigDecimal total = scaleOrZero(this.totalAmount);
        BigDecimal paid = scaleOrZero(this.paidAmount);

        if (total.compareTo(ZERO) == 0) {
            this.status = hasCompletedRefunds ? PaymentStatus.REFUNDED : PaymentStatus.PAID;
        } else if (paid.compareTo(total) >= 0) {
            this.status = PaymentStatus.PAID;
        } else if (paid.compareTo(ZERO) > 0) {
            this.status = PaymentStatus.PARTIALLY_PAID;
        } else {
            this.status = hasCompletedRefunds ? PaymentStatus.REFUNDED : PaymentStatus.PENDING;
        }
    }

    public String getInvoiceDetails() {
        return String.format(
                "Invoice #%d | Booking #%s | Rooms: %s | Packages: %s | Services: %s | Taxes: %s | Discounts: %s | Total: %s | Paid: %s | Balance: %s | Status: %s | Issued: %s",
                invoiceId,
                booking != null ? String.valueOf(booking.getBookingId()) : "N/A",
                scaleOrZero(roomCharges),
                scaleOrZero(packageCharges),
                scaleOrZero(serviceCharges),
                scaleOrZero(taxes),
                scaleOrZero(discounts),
                scaleOrZero(totalAmount),
                scaleOrZero(paidAmount),
                calculateRemainingBalance(),
                status,
                issuedDate
        );
    }

    private void ensureNotIssued() {
        if (issued) {
            throw new IllegalStateException("Issued invoice is immutable; original charges cannot be modified.");
        }
    }

    private static BigDecimal normalizeNonNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            return ZERO;
        }
        BigDecimal scaled = scale(value);
        if (scaled.compareTo(ZERO) < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative.");
        }
        return scaled;
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scaleOrZero(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    // ================= Getters and Setters =================

    public int getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(int invoiceId) {
        this.invoiceId = invoiceId;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        ensureNotIssued();
        this.booking = booking;
    }

    public BigDecimal getRoomCharges() {
        return roomCharges;
    }

    public void setRoomCharges(BigDecimal roomCharges) {
        ensureNotIssued();
        this.roomCharges = normalizeNonNegative(roomCharges, "Room charges");
    }

    public BigDecimal getPackageCharges() {
        return packageCharges;
    }

    public void setPackageCharges(BigDecimal packageCharges) {
        ensureNotIssued();
        this.packageCharges = normalizeNonNegative(packageCharges, "Package charges");
    }

    public BigDecimal getServiceCharges() {
        return serviceCharges;
    }

    public void setServiceCharges(BigDecimal serviceCharges) {
        ensureNotIssued();
        this.serviceCharges = normalizeNonNegative(serviceCharges, "Service charges");
    }

    public BigDecimal getTaxes() {
        return taxes;
    }

    public void setTaxes(BigDecimal taxes) {
        ensureNotIssued();
        this.taxes = normalizeNonNegative(taxes, "Taxes");
    }

    public BigDecimal getDiscounts() {
        return discounts;
    }

    public void setDiscounts(BigDecimal discounts) {
        ensureNotIssued();
        this.discounts = normalizeNonNegative(discounts, "Discounts");
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        ensureNotIssued();
        this.totalAmount = normalizeNonNegative(totalAmount, "Total amount");
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        throw new IllegalStateException("Invoice paidAmount can only be modified through controlled payment and refund settlement workflows.");
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        throw new IllegalStateException("Invoice status can only be modified through controlled payment and refund settlement workflows.");
    }

    public LocalDateTime getIssuedDate() {
        return issuedDate;
    }

    public void setIssuedDate(LocalDateTime issuedDate) {
        ensureNotIssued();
        this.issuedDate = issuedDate;
    }

    @Override
    public String toString() {
        return "Invoice{" +
                "invoiceId=" + invoiceId +
                ", bookingId=" + (booking != null ? booking.getBookingId() : null) +
                ", totalAmount=" + totalAmount +
                ", paidAmount=" + paidAmount +
                ", status=" + status +
                '}';
    }
}
