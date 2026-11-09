package com.hotel.Idao;

import com.hotel.model.Stay;

public interface IStayDAO extends IGenericDAO<Stay>
{
    Stay findByBookingId(int bookingId);
}
