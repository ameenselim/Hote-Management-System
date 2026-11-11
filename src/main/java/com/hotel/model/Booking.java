package com.hotel.model;

import com.hotel.model.enums.BookingStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "Bookings")
public class Booking
{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int bookingId;

    @Column(nullable = false, unique = true)
    private String bookingReference;

    private LocalDate createdDate = LocalDate.now();

    private LocalDate checkInDate;

    private LocalDate checkOutDate;

    private int numberOfGuests;

    @Enumerated(EnumType.STRING)
    private BookingStatus bookingStatus = BookingStatus.PENDING;

    @Column(precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BookingRoom> bookingRooms = new ArrayList<>();

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL,orphanRemoval = true)
    private List<BookingPackage> bookingPackages = new ArrayList<>();

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL,orphanRemoval = true)
    private List<BookingService> bookingServices = new ArrayList<>();

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BookingGuest> bookingGuests = new ArrayList<>();

    @OneToOne(mappedBy = "booking", fetch = FetchType.LAZY)
    private Invoice invoice;

    @OneToMany(mappedBy = "booking", fetch = FetchType.LAZY)
    private List<Payment> payments = new ArrayList<>();

    @OneToMany(mappedBy = "booking", fetch = FetchType.LAZY)
    private List<Stay> stays = new ArrayList<>();

    public Booking()
    {
    }
    public Booking(String bookingReference, LocalDate createdDate, LocalDate checkInDate, LocalDate checkOutDate, int numberOfGuests, BookingStatus bookingStatus, BigDecimal totalAmount , List<BookingPackage> bookingPackages , List<BookingService> bookingServices , List<BookingRoom> bookingRooms , List<BookingGuest> bookingGuests)
    {
        this.bookingReference = bookingReference;
        this.createdDate = createdDate;
        this.checkInDate = checkInDate;
        this.checkOutDate = checkOutDate;
        this.numberOfGuests = numberOfGuests;
        this.bookingStatus = bookingStatus;
        this.totalAmount = totalAmount;
        this.bookingPackages = bookingPackages;
        this.bookingServices = bookingServices;
        this.bookingRooms = bookingRooms;
        this.bookingGuests = bookingGuests;
    }

    // Getters and Setters

    public int getBookingId() {
        return bookingId;
    }

    public void setBookingId(int bookingId) {
        this.bookingId = bookingId;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public void setBookingReference(String bookingReference) {
        this.bookingReference = bookingReference;
    }

    public LocalDate getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDate createdDate) {
        this.createdDate = createdDate;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public LocalDate getCheckOutDate() {
        return checkOutDate;
    }

    public void setCheckOutDate(LocalDate checkOutDate) {
        this.checkOutDate = checkOutDate;
    }

    public int getNumberOfGuests() {return numberOfGuests; }

    public void setNumberOfGuests(int numberOfGuests) {this.numberOfGuests = numberOfGuests; }

    public BookingStatus getBookingStatus() {
        return bookingStatus;
    }

    public void setBookingStatus(BookingStatus bookingStatus) {
        this.bookingStatus = bookingStatus;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public List<BookingRoom> getBookingRooms() { return bookingRooms; }

    public List<BookingPackage> getBookingPackages() { return bookingPackages; }

    public List<BookingService> getBookingServices() { return bookingServices; }

    public List<BookingGuest> getBookingGuests() { return bookingGuests; }

    public void setBookingRooms(List<BookingRoom> bookingRooms) {
        this.bookingRooms = bookingRooms;
    }

    public void setBookingPackages(List<BookingPackage> bookingPackages) {
        this.bookingPackages = bookingPackages;
    }

    public void setBookingServices(List<BookingService> bookingServices) {
        this.bookingServices = bookingServices;
    }

    public void setBookingGuests(List<BookingGuest> bookingGuests) {
        this.bookingGuests = bookingGuests;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public List<Payment> getPayments() {
        return payments;
    }

    public void setPayments(List<Payment> payments) {
        this.payments = payments != null ? payments : new ArrayList<>();
    }

    public List<Stay> getStays() {
        return stays;
    }

    public void setStays(List<Stay> stays) {
        this.stays = stays != null ? stays : new ArrayList<>();
    }
}