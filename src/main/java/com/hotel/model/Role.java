package com.hotel.model;

import com.hotel.model.enums.RoleType;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int roleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true)
    private RoleType roleType;

    @OneToMany(mappedBy = "role")
    private List<User> users = new ArrayList<>();

    // Default Constructor
    public Role() {
    }

    public Role(RoleType roleType) {
        this.roleType = roleType;
    }

    public Role(int roleId, RoleType roleType) {
        this.roleId = roleId;
        this.roleType = roleType;
    }

    // ================= UML Methods =================

    /**
     * Returns the list of system permissions granted to this role based on its RoleType.
     *
     * @return list of permission keys
     */
    public List<String> getPermissions() {
        if (roleType == null) {
            return Collections.emptyList();
        }
        return switch (roleType) {
            case ADMINISTRATOR -> List.of(
                    "ALL_PERMISSIONS",
                    "MANAGE_USERS",
                    "MANAGE_ROLES",
                    "MANAGE_ROOMS",
                    "MANAGE_BOOKINGS",
                    "MANAGE_EMPLOYEES",
                    "MANAGE_SERVICES",
                    "VIEW_REPORTS",
                    "MANAGE_FINANCES"
            );
            case MANAGER -> List.of(
                    "MANAGE_ROOMS",
                    "MANAGE_BOOKINGS",
                    "MANAGE_EMPLOYEES",
                    "MANAGE_SERVICES",
                    "VIEW_REPORTS"
            );
            case RECEPTIONIST -> List.of(
                    "VIEW_ROOMS",
                    "MANAGE_BOOKINGS",
                    "CHECK_IN",
                    "CHECK_OUT",
                    "ADD_SERVICES",
                    "VIEW_GUESTS"
            );
            case ACCOUNTANT -> List.of(
                    "VIEW_BOOKINGS",
                    "MANAGE_INVOICES",
                    "PROCESS_PAYMENTS",
                    "PROCESS_REFUNDS",
                    "VIEW_REPORTS"
            );
            case HOUSEKEEPING -> List.of(
                    "VIEW_ROOMS",
                    "VIEW_HOUSEKEEPING_TASKS",
                    "UPDATE_CLEANING_STATUS"
            );
            case MAINTENANCE -> List.of(
                    "VIEW_ROOMS",
                    "VIEW_MAINTENANCE_REQUESTS",
                    "UPDATE_MAINTENANCE_STATUS"
            );
        };
    }

    /**
     * Checks whether this role holds a specific permission.
     *
     * @param permission permission string to check
     * @return true if granted, false otherwise
     */
    public boolean hasPermission(String permission) {
        if (permission == null || permission.trim().isEmpty()) {
            return false;
        }
        List<String> permissions = getPermissions();
        return permissions.contains("ALL_PERMISSIONS") || permissions.contains(permission.trim().toUpperCase());
    }

    // ================= Getters and Setters =================

    public int getRoleId() {
        return roleId;
    }

    public void setRoleId(int roleId) {
        this.roleId = roleId;
    }

    public RoleType getRoleType() {
        return roleType;
    }

    public void setRoleType(RoleType roleType) {
        this.roleType = roleType;
    }

    public List<User> getUsers() {
        return users;
    }

    public void setUsers(List<User> users) {
        this.users = users;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Role role)) return false;
        return roleType == role.roleType;
    }

    @Override
    public int hashCode() {
        return roleType != null ? roleType.hashCode() : 0;
    }

    @Override
    public String toString() {
        return "Role{" +
                "roleId=" + roleId +
                ", roleType=" + roleType +
                '}';
    }
}
