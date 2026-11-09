package com.hotel.service;

import com.hotel.Idao.IStayDAO;
import com.hotel.model.Booking;
import com.hotel.model.BookingRoom;
import com.hotel.model.Stay;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Service class for managing guest stays (actual check-in/check-out).
 * Handles the operational lifecycle of a stay from check-in to check-out.
 */
public class StayService {

    private final IStayDAO stayDAO;

    public StayService(IStayDAO stayDAO) {
        this.stayDAO = stayDAO;
    }

    /**
     * Performs guest check-in by creating a new Stay record linked to the booking.
     */
    public Stay checkIn(Booking booking, LocalDateTime checkInTime) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking cannot be null.");
        }
        if (checkInTime == null) {
            throw new IllegalArgumentException("Check-in time cannot be null.");
        }

        // Check if a stay already exists for this booking
        Stay existingStay = stayDAO.findByBookingId(booking.getBookingId());
        if (existingStay != null) {
            throw new IllegalStateException("A stay already exists for booking ID: "
                    + booking.getBookingId());
        }

        Stay stay = new Stay(booking, checkInTime);
        stayDAO.save(stay);
        return stay;
    }

    /**
     * Performs guest check-out by updating the Stay record with the actual check-out time
     * and calculating accommodation charges.
     */
    public Stay checkOut(int stayId, LocalDateTime checkOutTime) {
        if (checkOutTime == null) {
            throw new IllegalArgumentException("Check-out time cannot be null.");
        }

        Stay stay = stayDAO.findById(stayId);
        if (stay == null) {
            throw new IllegalArgumentException("Stay not found with ID: " + stayId);
        }
        if (stay.isCheckedOut()) {
            throw new IllegalStateException("Guest has already checked out.");
        }

        stay.setActualCheckOut(checkOutTime);

        // Calculate charges based on actual nights and booking room rates
        BigDecimal totalNightlyRate = calculateTotalNightlyRate(stay.getBooking());
        BigDecimal charges = stay.calculateCharges(totalNightlyRate);
        stay.setAccommodationCharges(charges);

        return stayDAO.update(stay);
    }

    /**
     * Retrieves a stay by its ID.
     */
    public Stay getStayById(int stayId) {
        return stayDAO.findById(stayId);
    }

    /**
     * Retrieves a stay by booking ID.
     */
    public Stay getStayByBookingId(int bookingId) {
        return stayDAO.findByBookingId(bookingId);
    }

    /**
     * Calculates the total accommodation charges for a stay based on actual duration
     * and the sum of nightly room rates from the associated booking.
     */
    public BigDecimal calculateStayCharges(Stay stay) {
        if (stay == null || stay.getBooking() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal nightlyRate = calculateTotalNightlyRate(stay.getBooking());
        return stay.calculateCharges(nightlyRate);
    }

    /**
     * Calculates the combined nightly rate from all rooms in the booking.
     */
    private BigDecimal calculateTotalNightlyRate(Booking booking) {
        if (booking == null || booking.getBookingRooms() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal totalRate = BigDecimal.ZERO;
        for (BookingRoom br : booking.getBookingRooms()) {
            if (br.getRoomRate() != null) {
                totalRate = totalRate.add(br.getRoomRate());
            }
        }
        return totalRate.setScale(2, RoundingMode.HALF_UP);
    }
}
