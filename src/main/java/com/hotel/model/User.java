package com.hotel.model;

import jakarta.persistence.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int userId;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private boolean isActive = true;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id")
    private Role role;

    @OneToOne(mappedBy = "user")
    private Employee employee;

    // Default Constructor
    public User() {
    }

    // Parameterized Constructor with raw password (automatically hashed)
    public User(String username, String rawPassword, Role role) {
        this(username, rawPassword, role, true);
    }

    public User(String username, String rawPassword, Role role, boolean isActive) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Username cannot be null or empty.");
        }
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty.");
        }
        this.username = username.trim();
        this.passwordHash = hashPassword(rawPassword.trim());
        this.role = role;
        this.isActive = isActive;
    }

    // ================= UML Methods =================

    /**
     * Authenticates the user with username and plain-text password.
     *
     * @param username input username
     * @param password input plain password
     * @return true if credentials match and user is active, false otherwise
     */
    public boolean login(String username, String password) {
        if (!this.isActive || username == null || password == null) {
            return false;
        }
        if (!this.username.equals(username.trim())) {
            return false;
        }
        String hashed = hashPassword(password.trim());
        return hashed != null && hashed.equals(this.passwordHash);
    }

    /**
     * Performs logout operations for the user.
     */
    public void logout() {
        // Can be extended for session invalidation / logging
    }

    /**
     * Changes user password after validating the old password.
     *
     * @param oldPass existing plain password
     * @param newPass new plain password
     */
    public void changePassword(String oldPass, String newPass) {
        if (oldPass == null || oldPass.trim().isEmpty()) {
            throw new IllegalArgumentException("Old password cannot be null or empty.");
        }
        if (newPass == null || newPass.trim().isEmpty()) {
            throw new IllegalArgumentException("New password cannot be null or empty.");
        }
        String hashedOld = hashPassword(oldPass.trim());
        if (!hashedOld.equals(this.passwordHash)) {
            throw new IllegalArgumentException("Current password does not match.");
        }
        this.passwordHash = hashPassword(newPass.trim());
    }

    // ================= Password Hashing Helper =================

    public static String hashPassword(String password) {
        if (password == null) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    // ================= Getters and Setters =================

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    @Override
    public String toString() {
        return "User{" +
                "userId=" + userId +
                ", username='" + username + '\'' +
                ", isActive=" + isActive +
                ", role=" + (role != null ? role.getRoleType() : "NONE") +
                '}';
    }
}
