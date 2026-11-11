package com.hotel.Idao;

import com.hotel.model.Package;

public interface IPackageDAO extends IGenericDAO<Package> {

    void delete(Package pkg);

    void delete(int id);

    boolean hasBookingHistory(int packageId);
}


