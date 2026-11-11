package com.hotel.Idao;

import com.hotel.model.Booking;

import java.time.LocalDate;

public interface IBookingDAO extends IGenericDAO<Booking> {
    boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId);

    boolean hasActiveOrFutureBookings(int roomId, LocalDate fromDate);

    boolean hasBookingHistory(int roomId);

    boolean hasPackageBookingHistory(int packageId);

    boolean hasServiceBookingHistory(int serviceId);

    boolean existsByBookingReference(String bookingReference, int excludeBookingId);
}


