package com.hotel.integration;

import com.hotel.model.Employee;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for EmployeeService against SQL Server (HotelDB).
 * Tests all 9 public methods with real database persistence, cascades, and constraints.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class EmployeeServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Role adminRole;
    private static Role managerRole;
    private static Employee sharedEmployee;
    private static Employee sharedLinkedEmployee;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();

        // Ensure roles exist in HotelDB
        adminRole = helper.roleService.getOrCreateRole(RoleType.ADMINISTRATOR);
        helper.trackRole(adminRole.getRoleId());

        managerRole = helper.roleService.getOrCreateRole(RoleType.MANAGER);
        helper.trackRole(managerRole.getRoleId());
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. createEmployee
    @Test
    @Order(1)
    @DisplayName("createEmployee: persists employee without user in HotelDB")
    void testCreateEmployee_Success() {
        String email = IntegrationTestHelper.unique("emp") + "@hotel.com";
        String phone = "010" + String.format(java.util.Locale.US, "%08d", (int) (Math.random() * 100000000));
        Employee emp = new Employee("  Alice Johnson  ", phone, "  " + email + "  ", "  Front Desk Clerk  ",
                LocalDate.of(2025, 1, 15), new BigDecimal("4500.50"));

        helper.employeeService.createEmployee(emp);
        assertTrue(emp.getEmployeeId() > 0, "Persisted employee must receive auto-generated ID from HotelDB");
        helper.trackEmployee(emp.getEmployeeId());
        sharedEmployee = emp;

        // Verify in DB via DAO
        Employee reloaded = helper.employeeDAO.findById(emp.getEmployeeId());
        assertNotNull(reloaded, "Employee must exist in HotelDB");
        assertEquals("Alice Johnson", reloaded.getName(), "Name must be trimmed");
        assertEquals(email, reloaded.getEmail(), "Email must be trimmed");
        assertEquals(phone, reloaded.getPhone(), "Phone must be trimmed");
        assertEquals("Front Desk Clerk", reloaded.getJobTitle(), "Job title must be trimmed");
        assertEquals(LocalDate.of(2025, 1, 15), reloaded.getHireDate());
        assertEquals(0, new BigDecimal("4500.50").compareTo(reloaded.getSalary()));
        assertNull(reloaded.getUser(), "Standalone employee should have null user");
    }

    @Test
    @Order(2)
    @DisplayName("createEmployee: validates nulls, blank names, negative salary, duplicate email and phone")
    void testCreateEmployee_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.createEmployee(null));

        Employee emptyName = new Employee("", "01011112222", "test@hotel.com", "Desk", null, BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.createEmployee(emptyName));

        Employee negativeSalary = new Employee("Bob", "01011112222", "test2@hotel.com", "Desk", null, new BigDecimal("-1.00"));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.createEmployee(negativeSalary));

        // Duplicate email in real DB
        Employee duplicateEmail = new Employee("Bob", "01099990000", sharedEmployee.getEmail(), "Desk", null, BigDecimal.TEN);
        IllegalStateException exEmail = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.createEmployee(duplicateEmail));
        assertTrue(exEmail.getMessage().contains("already in use"));

        // Duplicate phone in real DB
        Employee duplicatePhone = new Employee("Bob", sharedEmployee.getPhone(), "unique@hotel.com", "Desk", null, BigDecimal.TEN);
        IllegalStateException exPhone = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.createEmployee(duplicatePhone));
        assertTrue(exPhone.getMessage().contains("already in use"));
    }

    // 2. registerEmployeeWithUser
    @Test
    @Order(3)
    @DisplayName("registerEmployeeWithUser: atomically persists Employee and cascaded User in HotelDB")
    void testRegisterEmployeeWithUser_Success() {
        String email = IntegrationTestHelper.unique("mgr") + "@hotel.com";
        String phone = "010" + String.format(java.util.Locale.US, "%08d", (int) (Math.random() * 100000000));
        String username = IntegrationTestHelper.unique("mgr_user");
        String rawPassword = "ManagerPassword#999";

        Employee emp = new Employee("Charlie Manager", phone, email, "General Manager",
                LocalDate.of(2024, 6, 1), new BigDecimal("12000.00"));

        Employee registered = helper.employeeService.registerEmployeeWithUser(emp, username, rawPassword, RoleType.ADMINISTRATOR);
        assertNotNull(registered);
        assertTrue(registered.getEmployeeId() > 0);
        assertNotNull(registered.getUser());
        assertTrue(registered.getUser().getUserId() > 0);

        helper.trackEmployee(registered.getEmployeeId());
        helper.trackUser(registered.getUser().getUserId());
        sharedLinkedEmployee = registered;

        // Verify in DB
        Employee reloaded = helper.employeeDAO.findById(registered.getEmployeeId());
        assertNotNull(reloaded);
        assertNotNull(reloaded.getUser());
        assertEquals(username, reloaded.getUser().getUsername());
        assertNotNull(reloaded.getUser().getRole());
        assertEquals(adminRole.getRoleId(), reloaded.getUser().getRole().getRoleId());

        // Verify user can log in
        User loggedIn = helper.userService.login(username, rawPassword);
        assertNotNull(loggedIn, "User created alongside employee must be authenticatable in HotelDB");
    }

    @Test
    @Order(4)
    @DisplayName("registerEmployeeWithUser: validates input parameters and duplicate username")
    void testRegisterEmployeeWithUser_Validations() {
        Employee emp = new Employee("Dave", null, null, "Clerk", null, BigDecimal.TEN);

        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(null, "u", "p", RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, null, "p", RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, "", "p", RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, "u", null, RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, "u", "", RoleType.MANAGER));
        assertThrows(IllegalArgumentException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, "u", "p", null));

        // Duplicate username in real DB
        IllegalStateException dupUserEx = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.registerEmployeeWithUser(emp, sharedLinkedEmployee.getUser().getUsername(), "p", RoleType.MANAGER));
        assertTrue(dupUserEx.getMessage().contains("already taken"));
    }

    // 3. getEmployeeById, getEmployeeByEmail, getAllEmployees
    @Test
    @Order(5)
    @DisplayName("Employee lookups: retrieves employees by ID, email, and list from HotelDB")
    void testEmployeeLookups() {
        // By ID
        Employee foundById = helper.employeeService.getEmployeeById(sharedEmployee.getEmployeeId());
        assertNotNull(foundById);
        assertEquals(sharedEmployee.getName(), foundById.getName());

        // By Email
        Employee foundByEmail = helper.employeeService.getEmployeeByEmail(sharedEmployee.getEmail());
        assertNotNull(foundByEmail);
        assertEquals(sharedEmployee.getEmployeeId(), foundByEmail.getEmployeeId());

        // By Email case/trim test
        Employee foundByEmailTrimmed = helper.employeeService.getEmployeeByEmail("  " + sharedEmployee.getEmail() + "  ");
        assertNotNull(foundByEmailTrimmed);

        // All employees
        List<Employee> all = helper.employeeService.getAllEmployees();
        assertNotNull(all);
        assertTrue(all.size() >= 2, "Must contain at least the 2 test employees created");

        // Negative / null cases
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.getEmployeeById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.getEmployeeById(-1));
        assertNull(helper.employeeService.getEmployeeById(999999));
        assertNull(helper.employeeService.getEmployeeByEmail(null));
        assertNull(helper.employeeService.getEmployeeByEmail(""));
        assertNull(helper.employeeService.getEmployeeByEmail("nonexistent_email_12345@domain.com"));
    }

    // 4. updateEmployee
    @Test
    @Order(6)
    @DisplayName("updateEmployee: updates fields in HotelDB and validates uniqueness")
    void testUpdateEmployee() {
        String newEmail = IntegrationTestHelper.unique("alice_upd") + "@hotel.com";
        String newPhone = "010" + String.format(java.util.Locale.US, "%08d", (int) (Math.random() * 100000000));

        sharedEmployee.setName("Alice Cooper");
        sharedEmployee.setEmail(newEmail);
        sharedEmployee.setPhone(newPhone);
        sharedEmployee.setJobTitle("Supervisor");
        sharedEmployee.setSalary(new BigDecimal("5500.00"));

        Employee updated = helper.employeeService.updateEmployee(sharedEmployee);
        assertNotNull(updated);
        assertEquals("Alice Cooper", updated.getName());
        assertEquals(newEmail, updated.getEmail());
        assertEquals(newPhone, updated.getPhone());
        assertEquals("Supervisor", updated.getJobTitle());
        assertEquals(0, new BigDecimal("5500.00").compareTo(updated.getSalary()));

        // Verify persisted state in HotelDB
        Employee reloaded = helper.employeeDAO.findById(sharedEmployee.getEmployeeId());
        assertEquals("Alice Cooper", reloaded.getName());
        assertEquals(newEmail, reloaded.getEmail());

        // Updating with own email and phone is allowed
        assertDoesNotThrow(() -> helper.employeeService.updateEmployee(sharedEmployee));

        // Colliding with another employee's email in real DB
        Employee collisionPayload = new Employee("Collision Tester", "01077776666", sharedLinkedEmployee.getEmail(), "Clerk", null, BigDecimal.TEN);
        collisionPayload.setEmployeeId(sharedEmployee.getEmployeeId());
        IllegalStateException exEmail = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.updateEmployee(collisionPayload));
        assertTrue(exEmail.getMessage().contains("already in use"));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.updateEmployee(null));
        Employee invalidId = new Employee("Name", null, null, null, null, BigDecimal.TEN);
        invalidId.setEmployeeId(0);
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.updateEmployee(invalidId));
        Employee nonExistent = new Employee("Name", null, null, null, null, BigDecimal.TEN);
        nonExistent.setEmployeeId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.updateEmployee(nonExistent));
    }

    // 5. assignRole(int, Role) and assignRole(int, RoleType)
    @Test
    @Order(7)
    @DisplayName("assignRole: updates user role in HotelDB and rejects employees without user")
    void testAssignRole() {
        // Employee without user account throws IllegalStateException
        IllegalStateException noUserEx = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.assignRole(sharedEmployee.getEmployeeId(), RoleType.MANAGER));
        assertTrue(noUserEx.getMessage().contains("does not have an associated User account"));

        IllegalStateException noUserEx2 = assertThrows(IllegalStateException.class,
                () -> helper.employeeService.assignRole(sharedEmployee.getEmployeeId(), managerRole));
        assertTrue(noUserEx2.getMessage().contains("does not have an associated User account"));

        // Employee with user: assign with Role entity
        helper.employeeService.assignRole(sharedLinkedEmployee.getEmployeeId(), managerRole);
        User reloadedUser1 = helper.userDAO.findById(sharedLinkedEmployee.getUser().getUserId());
        assertNotNull(reloadedUser1.getRole());
        assertEquals(managerRole.getRoleId(), reloadedUser1.getRole().getRoleId());

        // Employee with user: assign with RoleType enum
        helper.employeeService.assignRole(sharedLinkedEmployee.getEmployeeId(), RoleType.ADMINISTRATOR);
        User reloadedUser2 = helper.userDAO.findById(sharedLinkedEmployee.getUser().getUserId());
        assertNotNull(reloadedUser2.getRole());
        assertEquals(adminRole.getRoleId(), reloadedUser2.getRole().getRoleId());

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.assignRole(0, managerRole));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.assignRole(sharedLinkedEmployee.getEmployeeId(), (Role) null));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.assignRole(0, RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.assignRole(sharedLinkedEmployee.getEmployeeId(), (RoleType) null));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.assignRole(999999, RoleType.ADMINISTRATOR));
    }

    // 6. deleteEmployee
    @Test
    @Order(8)
    @DisplayName("deleteEmployee: deletes standalone employee and employee with cascaded user from HotelDB")
    void testDeleteEmployee() {
        // 1. Delete standalone employee
        int empId = sharedEmployee.getEmployeeId();
        helper.employeeService.deleteEmployee(empId);
        assertNull(helper.employeeDAO.findById(empId), "Standalone employee must be deleted from HotelDB");

        // 2. Delete linked employee (should cascade delete its User account)
        int linkedEmpId = sharedLinkedEmployee.getEmployeeId();
        int linkedUserId = sharedLinkedEmployee.getUser().getUserId();

        helper.employeeService.deleteEmployee(linkedEmpId);
        assertNull(helper.employeeDAO.findById(linkedEmpId), "Linked employee must be deleted from HotelDB");
        assertNull(helper.userDAO.findById(linkedUserId), "Cascaded user account must also be deleted from HotelDB");

        // Validations
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.deleteEmployee(0));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.deleteEmployee(-1));
        assertThrows(IllegalArgumentException.class, () -> helper.employeeService.deleteEmployee(999999));
    }
}
