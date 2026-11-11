package com.hotel.model;

import jakarta.persistence.*;

@Entity
@Table(name = "BookingGuests")
public class BookingGuest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "guest_id", nullable = false)
    private Guest guest;

    @Column(nullable = false)
    private String guestRole;

    public BookingGuest() {
    }

    public BookingGuest(Guest guest, String guestRole) {
        this.guest = guest;
        this.guestRole = guestRole;
    }

    public BookingGuest(Booking booking, Guest guest, String guestRole) {
        this.booking = booking;
        this.guest = guest;
        this.guestRole = guestRole;
    }

    // ================= UML Methods =================

    /**
     * Updates the role of this guest in the booking.
     *
     * @param newRole the new role (cannot be null or blank)
     */
    public void updateGuestRole(String newRole) {
        if (newRole == null || newRole.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest role cannot be null or blank.");
        }
        this.guestRole = newRole.trim();
    }

    /**
     * Returns the associated Guest entity according to UML.
     *
     * @return Guest entity
     */
    public Guest getGuestDetails() {
        return getGuest();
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

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Guest getGuest() {
        return guest;
    }

    public void setGuest(Guest guest) {
        this.guest = guest;
    }

    public String getGuestRole() {
        return guestRole;
    }

    public void setGuestRole(String guestRole) {
        this.guestRole = guestRole;
    }

    @Override
    public String toString() {
        return "BookingGuest{" +
                "id=" + id +
                ", guestId=" + (guest != null ? guest.getId() : null) +
                ", guestRole='" + guestRole + '\'' +
                '}';
    }
}
