package com.hotel.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a guest's physical stay in a room under a Booking.
 * Never alters RoomStatus and contains no financial calculations.
 */
@Entity
@Table(name = "stays")
public class Stay {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stay_id")
    private int stayId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guest_id", nullable = false)
    private Guest guest;

    @Column(name = "actual_check_in", nullable = false)
    private LocalDateTime actualCheckIn;

    @Column(name = "actual_check_out", nullable = true)
    private LocalDateTime actualCheckOut;

    public Stay() {
    }

    public Stay(Booking booking, Room room, Guest guest, LocalDateTime actualCheckIn) {
        this.booking = Objects.requireNonNull(booking, "Booking cannot be null.");
        this.room = Objects.requireNonNull(room, "Room cannot be null.");
        this.guest = Objects.requireNonNull(guest, "Guest cannot be null.");
        this.actualCheckIn = actualCheckIn != null ? actualCheckIn : LocalDateTime.now();
    }

    // ================= Domain Helper Methods =================

    /**
     * Records check-in state for the given Booking without altering RoomStatus.
     */
    public void checkIn(Booking booking) {
        this.booking = Objects.requireNonNull(booking, "Booking cannot be null.");
        if (this.actualCheckIn == null) {
            this.actualCheckIn = LocalDateTime.now();
        }
    }

    /**
     * Records checkout timestamp without altering RoomStatus.
     * Final checkout detection and Invoice generation are coordinated by StayService.
     */
    public void checkOut(LocalDateTime checkOutTime) {
        if (this.actualCheckOut != null) {
            throw new IllegalStateException("Stay has already been checked out.");
        }
        LocalDateTime resolvedTime = checkOutTime != null ? checkOutTime : LocalDateTime.now();
        if (this.actualCheckIn != null && resolvedTime.isBefore(this.actualCheckIn)) {
            throw new IllegalArgumentException("Check-out time cannot be before actual check-in time.");
        }
        this.actualCheckOut = resolvedTime;
    }

    public boolean isActive() {
        return actualCheckOut == null;
    }

    // ================= Getters and Setters =================

    public int getStayId() {
        return stayId;
    }

    public void setStayId(int stayId) {
        this.stayId = stayId;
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

    public Guest getGuest() {
        return guest;
    }

    public void setGuest(Guest guest) {
        this.guest = guest;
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
        this.actualCheckOut = actualCheckOut;
    }

    @Override
    public String toString() {
        return "Stay{" +
                "stayId=" + stayId +
                ", bookingId=" + (booking != null ? booking.getBookingId() : null) +
                ", roomId=" + (room != null ? room.getRoomId() : null) +
                ", guestId=" + (guest != null ? guest.getGuestId() : null) +
                ", actualCheckIn=" + actualCheckIn +
                ", actualCheckOut=" + actualCheckOut +
                '}';
    }
}
