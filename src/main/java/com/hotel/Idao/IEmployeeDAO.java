package com.hotel.Idao;

import com.hotel.model.Employee;

public interface IEmployeeDAO extends IGenericDAO<Employee> {

    Employee findByEmail(String email);

    Employee findByUserId(int userId);

    boolean existsByEmail(String email, int excludeEmployeeId);

    boolean existsByPhone(String phone, int excludeEmployeeId);
}
