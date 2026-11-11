package com.hotel.service;

import com.hotel.model.Booking;
import com.hotel.model.BookingRoom;
import com.hotel.model.Room;
import com.hotel.model.Stay;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Stay entity logic and validation.
 */
class StayUnitTest {

    private Booking booking;
    private Room room;

    @BeforeEach
    void setUp() {
        booking = new Booking();
        booking.setBookingReference("STAY-REF-001");

        room = new Room("101", 2, new BigDecimal("150.00"), RoomStatus.AVAILABLE);
        room.setRoomId(101);

        BookingRoom bookingRoom = new BookingRoom(room, room.getPrice());
        bookingRoom.setBooking(booking);
        booking.getBookingRooms().add(bookingRoom);
    }

    // ==================== Valid Check-in / Check-out ====================

    @Test
    @DisplayName("Valid check-in and check-out sets timestamps properly")
    void testValidCheckInAndCheckOut() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        LocalDateTime checkOut = LocalDateTime.of(2026, 11, 13, 11, 0);

        Stay stay = new Stay(booking, checkIn);
        stay.setActualCheckOut(checkOut);

        assertEquals(checkIn, stay.getActualCheckIn());
        assertEquals(checkOut, stay.getActualCheckOut());
        assertTrue(stay.isCheckedOut());
    }

    @Test
    @DisplayName("Stay creation throws when booking is null")
    void testNullBookingThrows() {
        LocalDateTime checkIn = LocalDateTime.now();
        assertThrows(IllegalArgumentException.class, () -> new Stay(null, checkIn));
    }

    @Test
    @DisplayName("Stay creation throws when check-in is null")
    void testNullCheckInThrows() {
        assertThrows(IllegalArgumentException.class, () -> new Stay(booking, null));
    }

    // ==================== Invalid Date Order ====================

    @Test
    @DisplayName("Check-out before check-in throws IllegalArgumentException")
    void testCheckOutBeforeCheckInThrows() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        Stay stay = new Stay(booking, checkIn);

        LocalDateTime invalidCheckOut = LocalDateTime.of(2026, 11, 9, 12, 0);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                stay.setActualCheckOut(invalidCheckOut)
        );
        assertTrue(ex.getMessage().contains("cannot be before"));
    }

    // ==================== Actual Duration Calculation ====================

    @Test
    @DisplayName("calculateActualNights: calculates 3 nights correctly")
    void testCalculateActualNights() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        LocalDateTime checkOut = LocalDateTime.of(2026, 11, 13, 10, 0);

        Stay stay = new Stay(booking, checkIn);
        stay.setActualCheckOut(checkOut);

        assertEquals(3, stay.calculateActualNights());
    }

    @Test
    @DisplayName("calculateActualNights: returns 0 when check-out has not occurred yet")
    void testCalculateActualNightsBeforeCheckOut() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        Stay stay = new Stay(booking, checkIn);

        assertEquals(0, stay.calculateActualNights());
    }

    // ==================== Accommodation Charge Calculation ====================

    @Test
    @DisplayName("calculateCharges: 3 nights * 150.00 = 450.00")
    void testCalculateCharges() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        LocalDateTime checkOut = LocalDateTime.of(2026, 11, 13, 11, 0);

        Stay stay = new Stay(booking, checkIn);
        stay.setActualCheckOut(checkOut);

        BigDecimal charges = stay.calculateCharges(new BigDecimal("150.00"));
        assertEquals(new BigDecimal("450.00"), charges);
    }

    @Test
    @DisplayName("calculateCharges: returns 0.00 if rate is null or non-positive")
    void testCalculateChargesWithZeroOrNullRate() {
        LocalDateTime checkIn = LocalDateTime.of(2026, 11, 10, 14, 0);
        LocalDateTime checkOut = LocalDateTime.of(2026, 11, 13, 11, 0);

        Stay stay = new Stay(booking, checkIn);
        stay.setActualCheckOut(checkOut);

        assertEquals(BigDecimal.ZERO, stay.calculateCharges(null));
        assertEquals(BigDecimal.ZERO, stay.calculateCharges(BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, stay.calculateCharges(new BigDecimal("-50.00")));
    }

    @Test
    @DisplayName("setAccommodationCharges throws on negative charges")
    void testNegativeAccommodationChargesThrows() {
        Stay stay = new Stay(booking, LocalDateTime.now());
        assertThrows(IllegalArgumentException.class, () ->
                stay.setAccommodationCharges(new BigDecimal("-10.00"))
        );
    }
}
