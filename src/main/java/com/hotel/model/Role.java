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

    // ================= Permission Accessors =================

    public List<String> getPermissions() {
        return roleType != null ? roleType.getPermissions() : Collections.emptyList();
    }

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

    // ================= Natural Key Equality =================
    // roleType is the immutable natural business key for Role.
    // Its hash code does not change upon persistence, avoiding mutable hash behavior in collections.

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Role role = (Role) o;
        return roleType != null && roleType == role.roleType;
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
