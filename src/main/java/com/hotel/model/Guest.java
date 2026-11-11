package com.hotel.model;

import com.hotel.model.enums.BookingStatus;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Entity
@Table(name = "guests")
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int guestId;

    private String firstName;

    private String lastName;

    private String phone;

    private String email;

    private String nationalId;

    private LocalDate dateOfBirth;

    private String nationality;

    private String address;

    @OneToMany(mappedBy = "guest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BookingGuest> bookingGuests = new ArrayList<>();

    // Default Constructor
    public Guest() {
    }

    // Parameterized Constructor (UML basic)
    public Guest(String firstName, String lastName, String phone, String email, String nationalId) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.email = email;
        this.nationalId = nationalId;
    }

    // Full Parameterized Constructor
    public Guest(String firstName, String lastName, String phone, String email,
                 String nationalId, LocalDate dateOfBirth, String nationality, String address) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.email = email;
        this.nationalId = nationalId;
        this.dateOfBirth = dateOfBirth;
        this.nationality = nationality;
        this.address = address;
    }

    // ================= UML Methods =================

    /**
     * Updates the contact details of the guest.
     *
     * @param phone new phone number
     * @param email new email address
     * @param address new physical address
     */
    public void updateGuestInfo(String phone, String email, String address) {
        if (phone != null && !phone.trim().isEmpty()) {
            this.phone = phone.trim();
        }
        if (email != null && !email.trim().isEmpty()) {
            this.email = email.trim();
        }
        if (address != null && !address.trim().isEmpty()) {
            this.address = address.trim();
        }
    }

    /**
     * Retrieves completed or past bookings associated with this guest.
     *
     * @return list of historical bookings
     */
    public List<Booking> getBookingHistory() {
        if (bookingGuests == null) {
            return Collections.emptyList();
        }
        LocalDate today = LocalDate.now();
        return bookingGuests.stream()
                .map(BookingGuest::getBooking)
                .filter(Objects::nonNull)
                .filter(b -> b.getBookingStatus() == BookingStatus.COMPLETED
                        || (b.getCheckOutDate() != null && b.getCheckOutDate().isBefore(today)))
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Retrieves active/current bookings associated with this guest.
     *
     * @return list of active bookings
     */
    public List<Booking> getCurrentBookings() {
        if (bookingGuests == null) {
            return Collections.emptyList();
        }
        LocalDate today = LocalDate.now();
        return bookingGuests.stream()
                .map(BookingGuest::getBooking)
                .filter(Objects::nonNull)
                .filter(b -> b.getBookingStatus() != BookingStatus.CANCELLED
                        && b.getBookingStatus() != BookingStatus.COMPLETED
                        && (b.getCheckOutDate() == null || !b.getCheckOutDate().isBefore(today)))
                .distinct()
                .collect(Collectors.toList());
    }

    // ================= Backward-Compatible ID accessors =================

    public int getId() {
        return guestId;
    }

    public void setId(int id) {
        this.guestId = id;
    }

    // ================= Getters and Setters =================

    public int getGuestId() {
        return guestId;
    }

    public void setGuestId(int guestId) {
        this.guestId = guestId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFullName() {
        if (firstName == null && lastName == null) return "";
        if (firstName == null) return lastName;
        if (lastName == null) return firstName;
        return firstName + " " + lastName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getNationalId() {
        return nationalId;
    }

    public void setNationalId(String nationalId) {
        this.nationalId = nationalId;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public List<BookingGuest> getBookingGuests() {
        return bookingGuests;
    }

    public void setBookingGuests(List<BookingGuest> bookingGuests) {
        this.bookingGuests = bookingGuests;
    }

    @Override
    public String toString() {
        return "Guest{" +
                "guestId=" + guestId +
                ", name='" + getFullName() + '\'' +
                ", phone='" + phone + '\'' +
                ", email='" + email + '\'' +
                ", nationalId='" + nationalId + '\'' +
                '}';
    }
}
