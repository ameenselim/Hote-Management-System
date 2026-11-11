package com.hotel.service;

import com.hotel.Idao.IRoleDAO;
import com.hotel.Idao.IUserDAO;
import com.hotel.dao.RoleDAO;
import com.hotel.dao.UserDAO;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;

import java.util.List;
import java.util.Objects;

public class UserService {

    private final IUserDAO userDAO;
    private final IRoleDAO roleDAO;

    public UserService() {
        this(new UserDAO(), new RoleDAO());
    }

    public UserService(IUserDAO userDAO, IRoleDAO roleDAO) {
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO cannot be null.");
        this.roleDAO = Objects.requireNonNull(roleDAO, "roleDAO cannot be null.");
    }

    // ================= User Operations =================

    public User registerUser(String username, String rawPassword, RoleType roleType) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be null or empty.");
        }
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty.");
        }
        if (roleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }

        if (userDAO.existsByUsername(username.trim())) {
            throw new IllegalStateException("Username '" + username.trim() + "' is already taken.");
        }

        Role role = roleDAO.findByRoleType(roleType);
        if (role == null) {
            role = new Role(roleType);
            roleDAO.save(role);
        }

        User user = new User(username.trim(), rawPassword.trim(), role);
        userDAO.save(user);
        return user;
    }

    public User login(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            return null;
        }
        User user = userDAO.findByUsername(username.trim());
        if (user != null && user.login(username, rawPassword)) {
            return user;
        }
        return null;
    }

    public void changePassword(int userId, String oldPassword, String newPassword) {
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }
        user.changePassword(oldPassword, newPassword);
        userDAO.update(user);
    }

    public void assignRole(int userId, Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }
        user.setRole(role);
        userDAO.update(user);
    }

    public void assignRole(int userId, RoleType newRoleType) {
        if (newRoleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        Role role = roleDAO.findByRoleType(newRoleType);
        if (role == null) {
            role = new Role(newRoleType);
            roleDAO.save(role);
        }

        user.setRole(role);
        userDAO.update(user);
    }

    public void setUserActive(int userId, boolean isActive) {
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }
        user.setActive(isActive);
        userDAO.update(user);
    }

    public User getUserById(int userId) {
        return userDAO.findById(userId);
    }

    public User getUserByUsername(String username) {
        return userDAO.findByUsername(username);
    }

    public List<User> getAllUsers() {
        return userDAO.findAll();
    }

    public void deleteUser(int userId) {
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }
        userDAO.deleteById(userId);
    }
}
