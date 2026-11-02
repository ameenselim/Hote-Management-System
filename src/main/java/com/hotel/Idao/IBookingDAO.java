package com.hotel.Idao;

import com.hotel.model.Booking;

import java.time.LocalDate;

public interface IBookingDAO  extends IGenericDAO<Booking>
{
// في IBookingDAO extends IGenericDAO<Booking>
    boolean existsOverlap(int roomId, LocalDate checkIn, LocalDate checkOut, int excludeBookingId);
}
