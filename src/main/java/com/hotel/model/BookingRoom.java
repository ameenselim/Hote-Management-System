package com.hotel.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "BookingRooms")
public class BookingRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // Room rate for this booking, which may differ from the standard room price
    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal roomRate;

    public BookingRoom() {
    }

    public BookingRoom(Room room, BigDecimal roomRate) {
        if (roomRate == null) {
            throw new IllegalArgumentException("Room rate cannot be null.");
        }
        if (roomRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Room rate cannot be negative.");
        }
        this.room = room;
        this.roomRate = roomRate;
    }

    public BookingRoom(Booking booking, Room room, BigDecimal roomRate) {
        if (roomRate == null) {
            throw new IllegalArgumentException("Room rate cannot be null.");
        }
        if (roomRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Room rate cannot be negative.");
        }
        this.booking = booking;
        this.room = room;
        this.roomRate = roomRate;
    }

    // ================= Business Logic =================

    /**
     * Calculates the cost of this room for the booking duration.
     * cost = roomRate * numberOfNights
     *
     * @return calculated room cost as BigDecimal with scale 2
     */
    public BigDecimal calculateRoomCost() {
        if (booking == null) {
            throw new IllegalStateException("Booking cannot be null.");
        }
        if (booking.getCheckInDate() == null || booking.getCheckOutDate() == null) {
            throw new IllegalStateException("Check-in and check-out dates cannot be null.");
        }
        if (!booking.getCheckOutDate().isAfter(booking.getCheckInDate())) {
            throw new IllegalStateException("Check-out date must be after check-in date.");
        }
        if (roomRate == null) {
            throw new IllegalStateException("Room rate cannot be null.");
        }
        if (roomRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Room rate cannot be negative.");
        }

        long numberOfNights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
        return roomRate.multiply(BigDecimal.valueOf(numberOfNights)).setScale(2, RoundingMode.HALF_UP);
    }

    // ================= UML Accessors =================

    public Room getRoomDetails() {
        return getRoom();
    }

    public Booking getBookingDetails() {
        return getBooking();
    }

    // ================= Getters and Setters =================

    public int getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public BigDecimal getRoomRate() {
        return roomRate;
    }

    public void setRoomRate(BigDecimal roomRate) {
        if (roomRate == null) {
            throw new IllegalArgumentException("Room rate cannot be null.");
        }
        if (roomRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Room rate cannot be negative.");
        }
        this.roomRate = roomRate;
    }

    @Override
    public String toString() {
        return "BookingRoom{" +
                "id=" + id +
                ", roomId=" + (room != null ? room.getRoomId() : null) +
                ", roomRate=" + roomRate +
                '}';
    }
}
