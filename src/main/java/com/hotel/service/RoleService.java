package com.hotel.service;

import com.hotel.Idao.IRoleDAO;
import com.hotel.dao.RoleDAO;
import com.hotel.model.Role;
import com.hotel.model.enums.RoleType;

import java.util.List;
import java.util.Objects;

public class RoleService {

    private final IRoleDAO roleDAO;

    public RoleService() {
        this(new RoleDAO());
    }

    public RoleService(IRoleDAO roleDAO) {
        this.roleDAO = Objects.requireNonNull(roleDAO, "roleDAO cannot be null.");
    }

    // ================= CRUD & Business Operations =================

    public void createRole(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        if (role.getRoleType() == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }
        Role existing = roleDAO.findByRoleType(role.getRoleType());
        if (existing != null) {
            throw new IllegalStateException("Role with type '" + role.getRoleType() + "' already exists.");
        }
        roleDAO.save(role);
    }

    public Role getOrCreateRole(RoleType roleType) {
        if (roleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }
        Role existing = roleDAO.findByRoleType(roleType);
        if (existing == null) {
            existing = new Role(roleType);
            roleDAO.save(existing);
        }
        return existing;
    }

    public Role getRoleById(int id) {
        return roleDAO.findById(id);
    }

    public Role getRoleByType(RoleType roleType) {
        if (roleType == null) {
            return null;
        }
        return roleDAO.findByRoleType(roleType);
    }

    public List<Role> getAllRoles() {
        return roleDAO.findAll();
    }

    public List<String> getPermissionsForRole(RoleType roleType) {
        if (roleType == null) {
            return List.of();
        }
        Role role = new Role(roleType);
        return role.getPermissions();
    }

    public void deleteRole(int id) {
        Role existing = roleDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Role not found with ID: " + id);
        }
        roleDAO.deleteById(id);
    }
}
