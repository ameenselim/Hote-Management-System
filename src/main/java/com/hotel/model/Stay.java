package com.hotel.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Represents an actual guest stay at the hotel.
 * Tracks the real check-in/check-out times (as opposed to the scheduled booking dates).
 * Each Stay is linked to exactly one Booking.
 */
@Entity
@Table(name = "Stays")
public class Stay {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int stayId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @Column(nullable = false)
    private LocalDateTime actualCheckIn;

    private LocalDateTime actualCheckOut;

    @Column(precision = 10, scale = 2)
    private BigDecimal accommodationCharges;

    @Column(length = 500)
    private String notes;

    // Default Constructor
    public Stay() {
    }

    // Parameterized Constructor
    public Stay(Booking booking, LocalDateTime actualCheckIn) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (actualCheckIn == null) {
            throw new IllegalArgumentException("Actual check-in time cannot be null.");
        }
        this.booking = booking;
        this.actualCheckIn = actualCheckIn;
    }

    // ==================== Getters and Setters ====================

    public int getStayId() {
        return stayId;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public LocalDateTime getActualCheckIn() {
        return actualCheckIn;
    }

    public void setActualCheckIn(LocalDateTime actualCheckIn) {
        this.actualCheckIn = actualCheckIn;
    }

    public LocalDateTime getActualCheckOut() {
        return actualCheckOut;
    }

    public void setActualCheckOut(LocalDateTime actualCheckOut) {
        if (actualCheckOut != null && this.actualCheckIn != null
                && actualCheckOut.isBefore(this.actualCheckIn)) {
            throw new IllegalArgumentException(
                    "Actual check-out cannot be before actual check-in.");
        }
        this.actualCheckOut = actualCheckOut;
    }

    public BigDecimal getAccommodationCharges() {
        return accommodationCharges;
    }

    public void setAccommodationCharges(BigDecimal accommodationCharges) {
        if (accommodationCharges != null && accommodationCharges.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Accommodation charges cannot be negative.");
        }
        this.accommodationCharges = accommodationCharges;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    // ==================== Business Methods ====================

    /**
     * Calculates the actual stay duration in nights.
     * Uses date-based calculation (ignores time portion for night counting).
     * Returns 0 if check-out has not occurred yet.
     */
    public long calculateActualNights() {
        if (actualCheckIn == null || actualCheckOut == null) {
            return 0;
        }
        LocalDate checkInDate = actualCheckIn.toLocalDate();
        LocalDate checkOutDate = actualCheckOut.toLocalDate();
        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        // Minimum 1 night if check-out is on the same day but after check-in
        return Math.max(nights, 0);
    }

    /**
     * Calculates accommodation charges based on actual nights stayed and
     * the total nightly rate from the booking's rooms.
     * Returns BigDecimal.ZERO if duration or room rates are not available.
     */
    public BigDecimal calculateCharges(BigDecimal nightlyRate) {
        if (nightlyRate == null || nightlyRate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        long nights = calculateActualNights();
        if (nights <= 0) {
            return BigDecimal.ZERO;
        }
        return nightlyRate.multiply(BigDecimal.valueOf(nights))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Checks whether the guest has checked out.
     */
    public boolean isCheckedOut() {
        return actualCheckOut != null;
    }
}
