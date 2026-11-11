package com.hotel.Idao;

import com.hotel.model.Guest;

public interface IGuestDAO extends IGenericDAO<Guest> {

    Guest findByNationalId(String nationalId);

    Guest findByEmail(String email);

    Guest findByPhone(String phone);

    boolean hasBookingHistory(int guestId);

    boolean existsByNationalId(String nationalId, int excludeGuestId);

    boolean existsByEmail(String email, int excludeGuestId);

    boolean existsByPhone(String phone, int excludeGuestId);
}
