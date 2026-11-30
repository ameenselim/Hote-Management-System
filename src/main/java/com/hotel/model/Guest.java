package com.hotel.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "guests")
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private int guestId;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    private String phone;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(unique = true, nullable = false)
    private String nationalId;

    private LocalDate dateOfBirth;

    private String nationality;

    private String address;

    // BookingGuest junction records must NEVER be deleted via cascade or orphan removal on Guest
    @OneToMany(mappedBy = "guest", fetch = FetchType.LAZY)
    private List<BookingGuest> bookingGuests = new ArrayList<>();

    @OneToMany(mappedBy = "guest", fetch = FetchType.LAZY)
    private List<Stay> stays = new ArrayList<>();

    // Default Constructor
    public Guest() {
    }

    // Parameterized Constructor (Basic)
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

    public List<Stay> getStays() {
        return stays;
    }

    public void setStays(List<Stay> stays) {
        this.stays = stays != null ? stays : new ArrayList<>();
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
