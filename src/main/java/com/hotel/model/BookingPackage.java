package com.hotel.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(name = "BookingPackages")
public class BookingPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int bookingPackageId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "package_id", nullable = false)
    private Package packageEntity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal packagePrice;

    // Default Constructor
    public BookingPackage() {
    }

    public BookingPackage(Package packageEntity, BigDecimal packagePrice) {
        if (packagePrice == null) {
            throw new IllegalArgumentException("Package price cannot be null.");
        }
        if (packagePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Package price cannot be negative.");
        }
        this.packageEntity = packageEntity;
        this.packagePrice = packagePrice;
    }

    // Parameterized Constructor
    public BookingPackage(Booking booking, Package packageEntity, BigDecimal packagePrice) {
        if (packagePrice == null) {
            throw new IllegalArgumentException("Package price cannot be null.");
        }
        if (packagePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Package price cannot be negative.");
        }
        this.booking = booking;
        this.packageEntity = packageEntity;
        this.packagePrice = packagePrice;
    }

    // ================= Business Logic / UML Methods =================

    /**
     * Calculates and returns the package cost using the stored packagePrice.
     *
     * @return package cost as BigDecimal with scale 2
     */
    public BigDecimal calculatePackageCost() {
        if (packagePrice == null) {
            throw new IllegalStateException("Package price cannot be null.");
        }
        if (packagePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Package price cannot be negative.");
        }
        return packagePrice.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Returns the associated Package entity according to UML.
     *
     * @return Package entity
     */
    public Package getPackageDetails() {
        return getPackageEntity();
    }

    /**
     * Returns the associated Booking entity according to UML.
     *
     * @return Booking entity
     */
    public Booking getBookingDetails() {
        return getBooking();
    }

    // ================= Getters and Setters =================

    public int getBookingPackageId() {
        return bookingPackageId;
    }

    public void setBookingPackageId(int bookingPackageId) {
        this.bookingPackageId = bookingPackageId;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Package getPackageEntity() {
        return packageEntity;
    }

    public void setPackageEntity(Package packageEntity) {
        this.packageEntity = packageEntity;
    }

    public BigDecimal getPackagePrice() {
        return packagePrice;
    }

    public void setPackagePrice(BigDecimal packagePrice) {
        if (packagePrice == null) {
            throw new IllegalArgumentException("Package price cannot be null.");
        }
        if (packagePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Package price cannot be negative.");
        }
        this.packagePrice = packagePrice;
    }

    @Override
    public String toString() {
        return "BookingPackage{" +
                "bookingPackageId=" + bookingPackageId +
                ", packageId=" + (packageEntity != null ? packageEntity.getPackageId() : null) +
                ", packagePrice=" + packagePrice +
                '}';
    }
}
