package com.hotel.service;

import com.hotel.Idao.IEmployeeDAO;
import com.hotel.Idao.IRoleDAO;
import com.hotel.Idao.IUserDAO;
import com.hotel.model.Employee;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EmployeeServiceUnitTest {

    private FakeEmployeeDAO fakeEmployeeDAO;
    private FakeUserDAO fakeUserDAO;
    private FakeRoleDAO fakeRoleDAO;
    private FakeHousekeepingTaskDAO fakeHousekeepingTaskDAO;
    private FakeMaintenanceRequestDAO fakeMaintenanceRequestDAO;
    private EmployeeService employeeService;

    private Role managerRole;

    @BeforeEach
    void setUp() {
        fakeEmployeeDAO = new FakeEmployeeDAO();
        fakeUserDAO = new FakeUserDAO();
        fakeRoleDAO = new FakeRoleDAO();
        fakeHousekeepingTaskDAO = new FakeHousekeepingTaskDAO();
        fakeMaintenanceRequestDAO = new FakeMaintenanceRequestDAO();
        employeeService = new EmployeeService(fakeEmployeeDAO, fakeUserDAO, fakeRoleDAO, fakeHousekeepingTaskDAO, fakeMaintenanceRequestDAO);

        managerRole = new Role(1, RoleType.MANAGER);
        fakeRoleDAO.save(managerRole);
    }

    @Test
    @DisplayName("createEmployee: creates and persists employee with string trimming")
    void testCreateEmployee_Success() {
        Employee emp = new Employee("  Sarah Connor  ", " 01012345678 ", " sarah@hotel.com ", " Front Desk ", LocalDate.now(), BigDecimal.valueOf(1500.00));
        employeeService.createEmployee(emp);

        assertEquals(1, fakeEmployeeDAO.findAll().size());
        assertEquals("Sarah Connor", emp.getName());
        assertEquals("01012345678", emp.getPhone());
        assertEquals("sarah@hotel.com", emp.getEmail());
    }

    @Test
    @DisplayName("createEmployee: rejects duplicate email and duplicate phone")
    void testCreateEmployee_DuplicateEmailAndPhone() {
        Employee emp1 = new Employee("Emp One", "01000000001", "emp1@hotel.com", "Desk", null, BigDecimal.TEN);
        employeeService.createEmployee(emp1);

        // Duplicate email
        Employee dupEmail = new Employee("Emp Two", "01000000002", "emp1@hotel.com", "Desk", null, BigDecimal.TEN);
        IllegalStateException exEmail = assertThrows(IllegalStateException.class, () -> employeeService.createEmployee(dupEmail));
        assertTrue(exEmail.getMessage().contains("already in use"));

        // Duplicate phone
        Employee dupPhone = new Employee("Emp Three", "01000000001", "emp3@hotel.com", "Desk", null, BigDecimal.TEN);
        IllegalStateException exPhone = assertThrows(IllegalStateException.class, () -> employeeService.createEmployee(dupPhone));
        assertTrue(exPhone.getMessage().contains("already in use"));
    }

    @Test
    @DisplayName("registerEmployeeWithUser: creates employee and user account with BCrypt password")
    void testRegisterEmployeeWithUser_Success() {
        Employee emp = new Employee("John Smith", "0123456789", "john@hotel.com", "Manager", LocalDate.now(), BigDecimal.valueOf(3000.00));
        String rawPassword = " pass word with space ";

        Employee created = employeeService.registerEmployeeWithUser(emp, "jsmith", rawPassword, RoleType.MANAGER);
        assertNotNull(created.getUser());
        assertEquals("jsmith", created.getUser().getUsername());
        assertTrue(BCrypt.checkpw(rawPassword, created.getUser().getPasswordHash()), "Untrimmed password must match BCrypt hash");
        assertEquals(managerRole, created.getUser().getRole());
    }

    @Test
    @DisplayName("updateEmployee: updates existing entity fields without replacing with detached object")
    void testUpdateEmployee_UpdatesExistingEntity() {
        Employee existing = new Employee("Original Name", "0111111111", "orig@hotel.com", "Clerk", LocalDate.now(), BigDecimal.valueOf(1200.00));
        employeeService.createEmployee(existing);
        int empId = existing.getEmployeeId();

        // Caller supplies updated object
        Employee updatePayload = new Employee("Updated Name", "0122222222", "updated@hotel.com", "Senior Clerk", LocalDate.now(), BigDecimal.valueOf(1800.00));
        updatePayload.setEmployeeId(empId);

        Employee updated = employeeService.updateEmployee(updatePayload);

        // Must update existing entity instance in DAO
        assertSame(existing, updated, "Service must update and return the managed entity");
        assertEquals("Updated Name", existing.getName());
        assertEquals("0122222222", existing.getPhone());
        assertEquals("updated@hotel.com", existing.getEmail());
        assertEquals(BigDecimal.valueOf(1800.00), existing.getSalary());
    }

    @Test
    @DisplayName("updateEmployee: allows keeping current email and phone, rejects collision with other employees")
    void testUpdateEmployee_DuplicateValidation() {
        Employee emp1 = new Employee("Emp 1", "0101111111", "emp1@hotel.com", "Title", null, BigDecimal.TEN);
        employeeService.createEmployee(emp1);

        Employee emp2 = new Employee("Emp 2", "0102222222", "emp2@hotel.com", "Title", null, BigDecimal.TEN);
        employeeService.createEmployee(emp2);

        // Keeping emp2's own email/phone succeeds
        emp2.setName("Emp 2 Updated");
        assertDoesNotThrow(() -> employeeService.updateEmployee(emp2));

        // Changing emp2 to emp1's email fails
        emp2.setEmail("emp1@hotel.com");
        assertThrows(IllegalStateException.class, () -> employeeService.updateEmployee(emp2));
    }

    @Test
    @DisplayName("assignRole: assigns Role or RoleType to employee's user account")
    void testAssignRole_RoleAndRoleType() {
        Role adminRole = new Role(2, RoleType.ADMINISTRATOR);
        fakeRoleDAO.save(adminRole);

        Employee emp = new Employee("Role Emp", "0105555555", "roleemp@hotel.com", "Desk", null, BigDecimal.TEN);
        employeeService.registerEmployeeWithUser(emp, "role_user", "pass", RoleType.MANAGER);
        int empId = emp.getEmployeeId();

        // Assign via Role
        employeeService.assignRole(empId, adminRole);
        assertEquals(adminRole, emp.getUser().getRole());

        // Assign via RoleType
        employeeService.assignRole(empId, RoleType.MANAGER);
        assertEquals(managerRole, emp.getUser().getRole());

        // Employee without user throws IllegalStateException
        Employee noUserEmp = new Employee("No User", "0106666666", "nouser@hotel.com", "Desk", null, BigDecimal.TEN);
        employeeService.createEmployee(noUserEmp);
        assertThrows(IllegalStateException.class, () -> employeeService.assignRole(noUserEmp.getEmployeeId(), adminRole));
        assertThrows(IllegalStateException.class, () -> employeeService.assignRole(noUserEmp.getEmployeeId(), RoleType.MANAGER));

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> employeeService.assignRole(0, adminRole));
        assertThrows(IllegalArgumentException.class, () -> employeeService.assignRole(0, RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class, () -> employeeService.assignRole(999, adminRole));
        assertThrows(IllegalArgumentException.class, () -> employeeService.assignRole(999, RoleType.MANAGER));
    }

    @Test
    @DisplayName("getEmployeeById, getEmployeeByEmail, getAllEmployees: retrievals and validations")
    void testGetEmployees_Retrievals() {
        Employee emp = new Employee("Lookup Emp", "0107777777", "lookup@hotel.com", "Desk", null, BigDecimal.TEN);
        employeeService.createEmployee(emp);
        int empId = emp.getEmployeeId();

        assertEquals(emp, employeeService.getEmployeeById(empId));
        assertNull(employeeService.getEmployeeById(999));
        assertThrows(IllegalArgumentException.class, () -> employeeService.getEmployeeById(0));
        assertThrows(IllegalArgumentException.class, () -> employeeService.getEmployeeById(-1));

        assertEquals(emp, employeeService.getEmployeeByEmail("lookup@hotel.com"));
        assertNull(employeeService.getEmployeeByEmail(null));
        assertNull(employeeService.getEmployeeByEmail(""));
        assertNull(employeeService.getEmployeeByEmail("notfound@hotel.com"));

        assertEquals(1, employeeService.getAllEmployees().size());
    }

    @Test
    @DisplayName("createEmployee, updateEmployee, deleteEmployee: validation errors")
    void testValidationErrors() {
        assertThrows(IllegalArgumentException.class, () -> employeeService.createEmployee(null));
        assertThrows(IllegalArgumentException.class, () -> employeeService.createEmployee(new Employee("", "phone", "email", "title", null, BigDecimal.TEN)));
        assertThrows(IllegalArgumentException.class, () -> employeeService.createEmployee(new Employee("Name", "phone", "email", "title", null, BigDecimal.valueOf(-10))));

        assertThrows(IllegalArgumentException.class, () -> employeeService.updateEmployee(null));
        Employee invalidId = new Employee("Name", "phone", "email", "title", null, BigDecimal.TEN);
        invalidId.setEmployeeId(0);
        assertThrows(IllegalArgumentException.class, () -> employeeService.updateEmployee(invalidId));
        Employee ghost = new Employee("Name", "phone", "email", "title", null, BigDecimal.TEN);
        ghost.setEmployeeId(999);
        assertThrows(IllegalArgumentException.class, () -> employeeService.updateEmployee(ghost));

        assertThrows(IllegalArgumentException.class, () -> employeeService.deleteEmployee(0));
        assertThrows(IllegalArgumentException.class, () -> employeeService.deleteEmployee(-1));
        assertThrows(IllegalArgumentException.class, () -> employeeService.deleteEmployee(999));
    }

    @Test
    @DisplayName("deleteEmployee: deletes employee and cascades to associated user")
    void testDeleteEmployee_CascadesToUser() {
        Employee emp = new Employee("Mark", "0109999999", "mark@hotel.com", "Supervisor", null, BigDecimal.TEN);
        employeeService.registerEmployeeWithUser(emp, "mark_user", "password123", RoleType.MANAGER);
        int empId = emp.getEmployeeId();
        int userId = emp.getUser().getUserId();

        fakeEmployeeDAO.setAssociatedUserDAO(fakeUserDAO);
        employeeService.deleteEmployee(empId);

        assertNull(employeeService.getEmployeeById(empId));
        assertNull(fakeUserDAO.findById(userId), "Associated User must also be removed when Employee is deleted");
    }

    @Test
    @DisplayName("deleteEmployee: rejects deletion when employee has assigned housekeeping tasks")
    void testDeleteEmployee_RejectsWhenHousekeepingTasksExist() {
        Employee emp = new Employee("Cleaner", "0108888888", "cleaner@hotel.com", "Housekeeper", null, BigDecimal.TEN);
        employeeService.createEmployee(emp);
        int empId = emp.getEmployeeId();

        com.hotel.model.Room room = new com.hotel.model.Room();
        room.setRoomId(101);
        com.hotel.model.HousekeepingTask task = new com.hotel.model.HousekeepingTask(room, emp, java.time.LocalDate.now());
        fakeHousekeepingTaskDAO.save(task);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> employeeService.deleteEmployee(empId));
        assertTrue(ex.getMessage().contains("historical housekeeping tasks"));
        assertNotNull(fakeEmployeeDAO.findById(empId), "Employee must not be deleted");
    }

    @Test
    @DisplayName("deleteEmployee: rejects deletion when employee has assigned maintenance requests")
    void testDeleteEmployee_RejectsWhenMaintenanceRequestsExist() {
        Employee emp = new Employee("Technician", "0107777777", "tech@hotel.com", "Maintainer", null, BigDecimal.TEN);
        employeeService.createEmployee(emp);
        int empId = emp.getEmployeeId();

        com.hotel.model.Room room = new com.hotel.model.Room();
        room.setRoomId(102);
        com.hotel.model.MaintenanceRequest req = new com.hotel.model.MaintenanceRequest(room, emp, "Fix AC", com.hotel.model.enums.Priority.HIGH);
        fakeMaintenanceRequestDAO.save(req);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> employeeService.deleteEmployee(empId));
        assertTrue(ex.getMessage().contains("historical maintenance requests"));
        assertNotNull(fakeEmployeeDAO.findById(empId), "Employee must not be deleted");
    }

    // ================= Test Doubles =================

    private static class FakeEmployeeDAO implements IEmployeeDAO {
        private final Map<Integer, Employee> db = new HashMap<>();
        private int sequence = 1;
        private FakeUserDAO userDAO;

        void setAssociatedUserDAO(FakeUserDAO userDAO) {
            this.userDAO = userDAO;
        }

        @Override
        public void save(Employee entity) {
            if (entity.getEmployeeId() <= 0) {
                entity.setEmployeeId(sequence++);
            }
            if (entity.getUser() != null && userDAO != null) {
                userDAO.save(entity.getUser());
            }
            db.put(entity.getEmployeeId(), entity);
        }

        @Override
        public Employee findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Employee> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Employee update(Employee entity) {
            db.put(entity.getEmployeeId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            Employee removed = db.remove(id);
            // Simulate JPA CascadeType.ALL / CascadeType.REMOVE to User
            if (removed != null && removed.getUser() != null && userDAO != null) {
                userDAO.deleteById(removed.getUser().getUserId());
            }
        }

        @Override
        public Employee findByEmail(String email) {
            if (email == null) return null;
            return db.values().stream()
                    .filter(e -> e.getEmail() != null && e.getEmail().equalsIgnoreCase(email.trim()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public Employee findByUserId(int userId) {
            return db.values().stream()
                    .filter(e -> e.getUser() != null && e.getUser().getUserId() == userId)
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public boolean existsByEmail(String email, int excludeEmployeeId) {
            if (email == null) return false;
            return db.values().stream()
                    .anyMatch(e -> e.getEmployeeId() != excludeEmployeeId
                            && e.getEmail() != null && e.getEmail().equalsIgnoreCase(email.trim()));
        }

        @Override
        public boolean existsByPhone(String phone, int excludeEmployeeId) {
            if (phone == null) return false;
            return db.values().stream()
                    .anyMatch(e -> e.getEmployeeId() != excludeEmployeeId
                            && e.getPhone() != null && e.getPhone().equals(phone.trim()));
        }
    }

    private static class FakeUserDAO implements IUserDAO {
        private final Map<Integer, User> db = new HashMap<>();
        private int sequence = 1;

        @Override
        public void save(User entity) {
            if (entity.getUserId() <= 0) {
                entity.setUserId(sequence++);
            }
            db.put(entity.getUserId(), entity);
        }

        @Override
        public User findById(int id) {
            return db.get(id);
        }

        @Override
        public List<User> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public User update(User entity) {
            db.put(entity.getUserId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }

        @Override
        public User findByUsername(String username) {
            if (username == null) return null;
            return db.values().stream()
                    .filter(u -> u.getUsername() != null && u.getUsername().equalsIgnoreCase(username.trim()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public boolean existsByUsername(String username) {
            return findByUsername(username) != null;
        }

        @Override
        public long countUsersByRoleId(int roleId) {
            return 0;
        }
    }

    private static class FakeRoleDAO implements IRoleDAO {
        private final Map<Integer, Role> db = new HashMap<>();
        private int sequence = 1;

        @Override
        public void save(Role entity) {
            if (entity.getRoleId() <= 0) {
                entity.setRoleId(sequence++);
            }
            db.put(entity.getRoleId(), entity);
        }

        @Override
        public Role findById(int id) {
            return db.get(id);
        }

        @Override
        public List<Role> findAll() {
            return new ArrayList<>(db.values());
        }

        @Override
        public Role update(Role entity) {
            db.put(entity.getRoleId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            db.remove(id);
        }

        @Override
        public Role findByRoleType(RoleType roleType) {
            if (roleType == null) return null;
            return db.values().stream()
                    .filter(r -> r.getRoleType() == roleType)
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public long countAssignedUsers(int roleId) {
            return 0;
        }
    }
}

