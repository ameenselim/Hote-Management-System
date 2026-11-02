package com.hotel.model;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "BookingPackages")
public class BookingPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int bookingPackageId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "package_id")
    private Package packageEntity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal packagePrice;

    // Default Constructor
    public BookingPackage() {
    }

    // Parameterized Constructor
    public BookingPackage(Booking booking, Package packageEntity,
                          BigDecimal packagePrice) {
        this.booking = booking;
        this.packageEntity = packageEntity;
        this.packagePrice = packagePrice;
    }

    // Getters and Setters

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
        this.packagePrice = packagePrice;
    }
}