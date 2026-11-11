package com.hotel.Idao;

import com.hotel.model.Employee;

public interface IEmployeeDAO extends IGenericDAO<Employee> {

    Employee findByEmail(String email);

    Employee findByUserId(int userId);
}
