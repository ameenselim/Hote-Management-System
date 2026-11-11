package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IRoleDAO;
import com.hotel.Idao.IUserDAO;
import com.hotel.dao.EmployeeDAO;
import com.hotel.dao.RoleDAO;
import com.hotel.dao.UserDAO;
import com.hotel.model.Employee;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public class EmployeeService {

    private final IEmployeeDAO employeeDAO;
    private final IUserDAO userDAO;
    private final IRoleDAO roleDAO;

    public EmployeeService() {
        this(new EmployeeDAO(), new UserDAO(), new RoleDAO());
    }

    public EmployeeService(IEmployeeDAO employeeDAO, IUserDAO userDAO, IRoleDAO roleDAO) {
        this.employeeDAO = Objects.requireNonNull(employeeDAO, "employeeDAO cannot be null.");
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO cannot be null.");
        this.roleDAO = Objects.requireNonNull(roleDAO, "roleDAO cannot be null.");
    }

    // ================= CRUD Operations =================

    public void createEmployee(Employee employee) {
        if (employee == null) {
            throw new IllegalArgumentException("Employee cannot be null.");
        }
        validateEmployee(employee);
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
        employee.setUser(user);

        employeeDAO.save(employee);
        return employee;
    }

    public Employee getEmployeeById(int id) {
        return employeeDAO.findById(id);
    }

    public Employee getEmployeeByEmail(String email) {
        return employeeDAO.findByEmail(email);
    }

    public List<Employee> getAllEmployees() {
        return employeeDAO.findAll();
    }

    public Employee updateEmployee(Employee employee) {
        if (employee == null) {
            throw new IllegalArgumentException("Employee cannot be null.");
        }
        validateEmployee(employee);

        Employee existing = employeeDAO.findById(employee.getEmployeeId());
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employee.getEmployeeId());
        }

        return employeeDAO.update(employee);
    }

    public Employee updateEmployeeInfo(int employeeId, String name, String phone, String email) {
        Employee existing = employeeDAO.findById(employeeId);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }

        existing.updateEmployeeInfo(name, phone, email);
        return employeeDAO.update(existing);
    }

    public void assignRole(int employeeId, Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role cannot be null.");
        }
        Employee existing = employeeDAO.findById(employeeId);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }

        existing.assignRole(role);
        employeeDAO.update(existing);
    }

    public void assignRole(int employeeId, RoleType roleType) {
        if (roleType == null) {
            throw new IllegalArgumentException("RoleType cannot be null.");
        }
        Employee existing = employeeDAO.findById(employeeId);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + employeeId);
        }

        Role role = roleDAO.findByRoleType(roleType);
        if (role == null) {
            role = new Role(roleType);
            roleDAO.save(role);
        }

        existing.assignRole(role);
        employeeDAO.update(existing);
    }

    public void deleteEmployee(int id) {
        Employee existing = employeeDAO.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Employee not found with ID: " + id);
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
