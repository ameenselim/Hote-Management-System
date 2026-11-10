package com.hotel.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Entity
@Table(name = "BookingServices")
public class BookingService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int bookingServiceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    private LocalDate serviceDate;

    // Default Constructor
    public BookingService() {
    }

    public BookingService(Service service, int quantity, BigDecimal unitPrice, LocalDate serviceDate) {
        if (unitPrice == null) {
            throw new IllegalArgumentException("Unit price cannot be null.");
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price cannot be negative.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.service = service;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.serviceDate = serviceDate;
    }

    // Parameterized Constructor
    public BookingService(Booking booking, Service service,
                          int quantity, BigDecimal unitPrice,
                          LocalDate serviceDate) {
        if (unitPrice == null) {
            throw new IllegalArgumentException("Unit price cannot be null.");
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Unit price cannot be negative.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.booking = booking;
        this.service = service;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.serviceDate = serviceDate;
    }

    // ================= Business Logic / UML Methods =================

    /**
     * Calculates the subtotal for this booked service: unitPrice * quantity
     *
     * @return calculated subtotal as BigDecimal with scale 2
     */
    public BigDecimal calculateSubtotal() {
        if (unitPrice == null) {
            throw new IllegalStateException("Unit price cannot be null.");
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Unit price cannot be negative.");
        }
        if (quantity <= 0) {
            throw new IllegalStateException("Quantity must be greater than zero.");
        }
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Updates the quantity of this booked service.
     *
     * @param quantity the new quantity (must be > 0)
     */
    public void updateQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.quantity = quantity;
    }

    /**
     * Returns the associated Service entity according to UML.
     *
     * @return Service entity
     */
    public Service getServiceDetails() {
        return getService();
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

    public int getBookingServiceId() {
        return bookingServiceId;
    }

    public void setBookingServiceId(int bookingServiceId) {
        this.bookingServiceId = bookingServiceId;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Service getService() {
        return service;
    }

    public void setService(Service service) {
        this.service = service;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public LocalDate getServiceDate() {
        return serviceDate;
    }

    public void setServiceDate(LocalDate serviceDate) {
        this.serviceDate = serviceDate;
    }

    @Override
    public String toString() {
        return "BookingService{" +
                "bookingServiceId=" + bookingServiceId +
                ", serviceId=" + (service != null ? service.getServiceId() : null) +
                ", quantity=" + quantity +
                ", unitPrice=" + unitPrice +
                ", serviceDate=" + serviceDate +
                '}';
    }
}
