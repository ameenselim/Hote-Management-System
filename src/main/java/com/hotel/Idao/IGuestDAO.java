package com.hotel.Idao;

import com.hotel.model.Guest;

public interface IGuestDAO extends IGenericDAO<Guest> {

    Guest findByNationalId(String nationalId);

    Guest findByEmail(String email);

    Guest findByPhone(String phone);
}
