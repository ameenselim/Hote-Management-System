package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.Idao.IRoleDAO;
import com.hotel.Idao.IUserDAO;
import com.hotel.dao.EmployeeDAO;
import com.hotel.dao.RoleDAO;
import com.hotel.dao.UserDAO;
import com.hotel.model.Employee;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.mindrot.jbcrypt.BCrypt;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public class EmployeeService {

    private final IEmployeeDAO employeeDAO;
    private final IUserDAO userDAO;
    private final IRoleDAO roleDAO;
    private final IHousekeepingTaskDAO housekeepingTaskDAO;
    private final IMaintenanceRequestDAO maintenanceRequestDAO;

    public EmployeeService(IEmployeeDAO employeeDAO,
                           IUserDAO userDAO,
                           IRoleDAO roleDAO,
                           IHousekeepingTaskDAO housekeepingTaskDAO,
                           IMaintenanceRequestDAO maintenanceRequestDAO) {
        this.employeeDAO = Objects.requireNonNull(employeeDAO, "employeeDAO cannot be null.");
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO cannot be null.");
        this.roleDAO = Objects.requireNonNull(roleDAO, "roleDAO cannot be null.");
        this.housekeepingTaskDAO = Objects.requireNonNull(housekeepingTaskDAO, "housekeepingTaskDAO cannot be null.");
        this.maintenanceRequestDAO = Objects.requireNonNull(maintenanceRequestDAO, "maintenanceRequestDAO cannot be null.");
    }

    // ================= CRUD Operations =================

    public void createEmployee(Employee employee) {
        if (employee == null) {
            throw new IllegalArgumentException("Employee cannot be null.");
        }
        validateEmployee(employee);

        if (employee.getEmail() != null && !employee.getEmail().trim().isEmpty()) {
            String trimmedEmail = employee.getEmail().trim();
            if (employeeDAO.existsByEmail(trimmedEmail, 0)) {
                throw new IllegalStateException("Email '" + trimmedEmail + "' is already in use by another employee.");
            }
            employee.setEmail(trimmedEmail);
        }

        if (employee.getPhone() != null && !employee.getPhone().trim().isEmpty()) {
            String trimmedPhone = employee.getPhone().trim();
            if (employeeDAO.existsByPhone(trimmedPhone, 0)) {
                throw new IllegalStateException("Phone '" + trimmedPhone + "' is already in use by another employee.");
            }
            employee.setPhone(trimmedPhone);
        }

        employee.setName(employee.getName().trim());
        if (employee.getJobTitle() != null) {
            employee.setJobTitle(employee.getJobTitle().trim());
        }

        employeeDAO.save(employee);
    }

    public Employee registerEmployeeWithUser(Employee employee, String username, String rawPassword, RoleType roleType) {
        if (employee == null) {
            throw new IllegalArgumentException("Employee cannot be null.");
        }
        validateEmployee(employee);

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

        if (employee.getEmail() != null && !employee.getEmail().trim().isEmpty()) {
            String trimmedEmail = employee.getEmail().trim();
            if (employeeDAO.existsByEmail(trimmedEmail, 0)) {
                throw new IllegalStateException("Email '" + trimmedEmail + "' is already in use by another employee.");
            }
            employee.setEmail(trimmedEmail);
        }

        if (employee.getPhone() != null && !employee.getPhone().trim().isEmpty()) {
            String trimmedPhone = employee.getPhone().trim();
            if (employeeDAO.existsByPhone(trimmedPhone, 0)) {
                throw new IllegalStateException("Phone '" + trimmedPhone + "' is already in use by another employee.");
            }
            employee.setPhone(trimmedPhone);
        }

        employee.setName(employee.getName().trim());
        if (employee.getJobTitle() != null) {
            employee.setJobTitle(employee.getJobTitle().trim());
        }

        // Hash raw password with BCrypt without trimming
        String passwordHash = BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
        User user = new User(trimmedUsername, passwordHash, role);
        employee.setUser(user);

        employeeDAO.save(employee);
        return employee;
    }

    public Employee getEmployeeById(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        return employeeDAO.findById(id);
    }

    public Employee getEmployeeByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        return employeeDAO.findByEmail(email.trim());
    }

    public List<Employee> getAllEmployees() {
        return employeeDAO.findAll();
    }

    public Employee updateEmployee(Employee employee) {
        if (employee == null) {
            throw new IllegalArgumentException("Employee cannot be null.");
        }
        if (employee.getEmployeeId() <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        validateEmployee(employee);

        Employee existing = employeeDAO.findById(employee.getEmployeeId());
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employee.getEmployeeId());
        }

        // Validate unique email excluding current employee
        if (employee.getEmail() != null && !employee.getEmail().trim().isEmpty()) {
            String trimmedEmail = employee.getEmail().trim();
            if (employeeDAO.existsByEmail(trimmedEmail, existing.getEmployeeId())) {
                throw new IllegalStateException("Email '" + trimmedEmail + "' is already in use by another employee.");
            }
            existing.setEmail(trimmedEmail);
        } else {
            existing.setEmail(null);
        }

        // Validate unique phone excluding current employee
        if (employee.getPhone() != null && !employee.getPhone().trim().isEmpty()) {
            String trimmedPhone = employee.getPhone().trim();
            if (employeeDAO.existsByPhone(trimmedPhone, existing.getEmployeeId())) {
                throw new IllegalStateException("Phone '" + trimmedPhone + "' is already in use by another employee.");
            }
            existing.setPhone(trimmedPhone);
        } else {
            existing.setPhone(null);
        }

        existing.setName(employee.getName().trim());
        existing.setJobTitle(employee.getJobTitle() != null ? employee.getJobTitle().trim() : null);
        existing.setHireDate(employee.getHireDate());
        existing.setSalary(employee.getSalary());

        return employeeDAO.update(existing);
    }

    public void assignRole(int employeeId, Role role) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        if (role.getRoleId() <= 0) {
            throw new IllegalArgumentException("Role must be a persisted entity with a positive ID.");
        }

        Employee existing = employeeDAO.findById(employeeId);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }
        if (existing.getUser() == null) {
            throw new IllegalStateException("Employee ID " + employeeId + " does not have an associated User account.");
        }

        Role persistedRole = roleDAO.findById(role.getRoleId());
        if (persistedRole == null) {
            throw new IllegalArgumentException("Role not found with ID: " + role.getRoleId());
        }

        existing.getUser().setRole(persistedRole);
        userDAO.update(existing.getUser());
    }

    public void assignRole(int employeeId, RoleType roleType) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        if (roleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }

        Employee existing = employeeDAO.findById(employeeId);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }
        if (existing.getUser() == null) {
            throw new IllegalStateException("Employee ID " + employeeId + " does not have an associated User account.");
        }

        Role role = roleDAO.findByRoleType(roleType);
        if (role == null) {
            throw new IllegalStateException("Role '" + roleType + "' is not configured in the system.");
        }

        existing.getUser().setRole(role);
        userDAO.update(existing.getUser());
    }

    public void deleteEmployee(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive.");
        }
        Employee existing = employeeDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + id);
        }

        // Protect historical housekeeping records
        if (housekeepingTaskDAO.existsByEmployeeId(id)) {
            throw new IllegalStateException("Cannot delete Employee ID " + id + " because they are referenced in historical housekeeping tasks.");
        }

        // Protect historical maintenance records
        if (maintenanceRequestDAO.existsByEmployeeId(id)) {
            throw new IllegalStateException("Cannot delete Employee ID " + id + " because they are referenced in historical maintenance requests.");
        }

        employeeDAO.deleteById(id);
    }

    // ================= Validations =================

    private void validateEmployee(Employee employee) {
        if (employee.getName() == null || employee.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Employee name cannot be null or empty.");
        }
        if (employee.getSalary() != null && employee.getSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Employee salary cannot be negative.");
        }
    }
}
