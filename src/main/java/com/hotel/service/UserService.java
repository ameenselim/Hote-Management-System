package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IRoleDAO;
import com.hotel.Idao.IUserDAO;
import com.hotel.dao.EmployeeDAO;
import com.hotel.dao.RoleDAO;
import com.hotel.dao.UserDAO;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.mindrot.jbcrypt.BCrypt;

import java.util.List;
import java.util.Objects;

public class UserService {

    private final IUserDAO userDAO;
    private final IRoleDAO roleDAO;
    private final IEmployeeDAO employeeDAO;

    public UserService() {
        this(new UserDAO(), new RoleDAO(), new EmployeeDAO());
    }

    public UserService(IUserDAO userDAO, IRoleDAO roleDAO) {
        this(userDAO, roleDAO, new EmployeeDAO());
    }

    public UserService(IUserDAO userDAO, IRoleDAO roleDAO, IEmployeeDAO employeeDAO) {
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO cannot be null.");
        this.roleDAO = Objects.requireNonNull(roleDAO, "roleDAO cannot be null.");
        this.employeeDAO = Objects.requireNonNull(employeeDAO, "employeeDAO cannot be null.");
    }

    // ================= User Operations =================

    public User registerUser(String username, String rawPassword, RoleType roleType) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be null or empty.");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty.");
        }
        if (roleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }

        String trimmedUsername = username.trim();
        if (userDAO.existsByUsername(trimmedUsername)) {
            throw new IllegalStateException("Username '" + trimmedUsername + "' is already taken.");
        }

        Role role = roleDAO.findByRoleType(roleType);
        if (role == null) {
            throw new IllegalStateException("Role '" + roleType + "' is not configured in the system.");
        }

        // Never trim passwords; use BCrypt with standard work factor 10
        String passwordHash = BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));

        User user = new User(trimmedUsername, passwordHash, role);
        userDAO.save(user);
        return user;
    }

    public User login(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            return null;
        }
        User user = userDAO.findByUsername(username.trim());
        if (user == null || !user.isActive()) {
            return null;
        }

        // Verify using standard BCrypt checkpw; never trim password
        if (BCrypt.checkpw(rawPassword, user.getPasswordHash())) {
            return user;
        }
        return null;
    }

    public void changePassword(int userId, String oldPassword, String newPassword) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        if (oldPassword == null || oldPassword.isEmpty()) {
            throw new IllegalArgumentException("Old password cannot be null or empty.");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            throw new IllegalArgumentException("New password cannot be null or empty.");
        }

        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        if (!BCrypt.checkpw(oldPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password does not match.");
        }

        user.setPasswordHash(BCrypt.hashpw(newPassword, BCrypt.gensalt(10)));
        userDAO.update(user);
    }

    public void assignRole(int userId, Role role) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        if (role.getRoleId() <= 0) {
            throw new IllegalArgumentException("Role must be a persisted entity with a positive ID.");
        }

        Role persistedRole = roleDAO.findById(role.getRoleId());
        if (persistedRole == null) {
            throw new IllegalArgumentException("Role not found with ID: " + role.getRoleId());
        }

        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        user.setRole(persistedRole);
        userDAO.update(user);
    }

    public void assignRole(int userId, RoleType newRoleType) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        if (newRoleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }

        Role role = roleDAO.findByRoleType(newRoleType);
        if (role == null) {
            throw new IllegalStateException("Role '" + newRoleType + "' is not configured in the system.");
        }

        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        user.setRole(role);
        userDAO.update(user);
    }

    public void setUserActive(int userId, boolean isActive) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }
        user.setActive(isActive);
        userDAO.update(user);
    }

    public User updateUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null.");
        }
        if (user.getUserId() <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }

        User existing = getUserById(user.getUserId());
        if (existing == null) {
            throw new IllegalArgumentException("User not found with ID: " + user.getUserId());
        }

        if (user.getUsername() == null || user.getUsername().trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be null or empty.");
        }
        String trimmed = user.getUsername().trim();
        if (!trimmed.equalsIgnoreCase(existing.getUsername()) && userDAO.existsByUsername(trimmed)) {
            throw new IllegalStateException("Username '" + trimmed + "' is already taken.");
        }
        existing.setUsername(trimmed);

        existing.setActive(user.isActive());

        if (user.getRole() != null) {
            if (user.getRole().getRoleId() <= 0) {
                throw new IllegalArgumentException("Role must be a persisted entity with a positive ID.");
            }
            Role persistedRole = roleDAO.findById(user.getRole().getRoleId());
            if (persistedRole == null) {
                throw new IllegalArgumentException("Role not found with ID: " + user.getRole().getRoleId());
            }
            existing.setRole(persistedRole);
        }

        return userDAO.update(existing);
    }

    public User getUserById(int userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        return userDAO.findById(userId);
    }

    public User getUserByUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        return userDAO.findByUsername(username.trim());
    }

    public List<User> getAllUsers() {
        return userDAO.findAll();
    }

    public void deleteUser(int userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive.");
        }
        User user = getUserById(userId);
        if (user == null) {
            throw new IllegalArgumentException("User not found with ID: " + userId);
        }

        // Direct user deletion is prevented if associated with an Employee
        if (employeeDAO.findByUserId(userId) != null) {
            throw new IllegalStateException("Cannot delete User ID " + userId + " because it is associated with an active Employee record.");
        }

        userDAO.deleteById(userId);
    }
}
