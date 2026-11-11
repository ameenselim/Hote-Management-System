package com.hotel.Idao;

import com.hotel.model.Role;
import com.hotel.model.enums.RoleType;

public interface IRoleDAO extends IGenericDAO<Role> {

    Role findByRoleType(RoleType roleType);

    long countAssignedUsers(int roleId);
}
