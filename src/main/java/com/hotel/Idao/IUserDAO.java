package com.hotel.Idao;

import com.hotel.model.User;

public interface IUserDAO extends IGenericDAO<User> {

    User findByUsername(String username);

    boolean existsByUsername(String username);

    long countUsersByRoleId(int roleId);
}
