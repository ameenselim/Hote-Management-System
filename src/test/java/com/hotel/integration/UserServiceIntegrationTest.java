package com.hotel.integration;

import com.hotel.model.Employee;
import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.junit.jupiter.api.*;
import org.mindrot.jbcrypt.BCrypt;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for UserService against SQL Server (HotelDB).
 * Tests all 11 public methods with real database persistence, BCrypt hashing,
 * and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class UserServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Role adminRole;
    private static Role managerRole;
    private static User sharedUser;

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

    // 1. registerUser
    @Test
    @Order(1)
    @DisplayName("registerUser: registers user in HotelDB with BCrypt hashed password")
    void testRegisterUser_Success() {
        String username = IntegrationTestHelper.unique("john_int");
        String rawPassword = " mySecretPassword#123 ";

        User user = helper.userService.registerUser(username, rawPassword, RoleType.ADMINISTRATOR);
        assertNotNull(user);
        assertTrue(user.getUserId() > 0, "Persisted User must have auto-generated positive ID in HotelDB");
        helper.trackUser(user.getUserId());
        sharedUser = user;

        // Verify in DB via DAO
        User reloaded = helper.userDAO.findById(user.getUserId());
        assertNotNull(reloaded, "User must exist in HotelDB");
        assertEquals(username, reloaded.getUsername());
        assertTrue(reloaded.isActive());
        assertNotNull(reloaded.getRole());
        assertEquals(adminRole.getRoleId(), reloaded.getRole().getRoleId());

        // Verify BCrypt hash
        assertNotEquals(rawPassword, reloaded.getPasswordHash());
        assertTrue(BCrypt.checkpw(rawPassword, reloaded.getPasswordHash()));
    }

    @Test
    @Order(2)
    @DisplayName("registerUser: validates blank fields and duplicate username in HotelDB")
    void testRegisterUser_Validations() {
        assertThrows(IllegalArgumentException.class, () -> helper.userService.registerUser(null, "pass", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.registerUser("", "pass", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.registerUser("u", null, RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.registerUser("u", "", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.registerUser("u", "pass", null));

        // Duplicate username in real DB
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.userService.registerUser(sharedUser.getUsername(), "otherPass", RoleType.MANAGER));
        assertTrue(ex.getMessage().contains("already taken"));
    }

    // 2. login
    @Test
    @Order(3)
    @DisplayName("login: authenticates credentials against HotelDB using BCrypt")
    void testLogin() {
        String rawPassword = " mySecretPassword#123 ";

        // Valid credentials
        User loggedIn = helper.userService.login(sharedUser.getUsername(), rawPassword);
        assertNotNull(loggedIn);
        assertEquals(sharedUser.getUserId(), loggedIn.getUserId());

        // Invalid password
        assertNull(helper.userService.login(sharedUser.getUsername(), "WrongPassword"));

        // Whitespace mismatch (untrimmed password preservation)
        assertNull(helper.userService.login(sharedUser.getUsername(), rawPassword.trim()));

        // Null checks
        assertNull(helper.userService.login(null, rawPassword));
        assertNull(helper.userService.login(sharedUser.getUsername(), null));
    }

    // 3. changePassword
    @Test
    @Order(4)
    @DisplayName("changePassword: verifies old password and updates BCrypt hash in HotelDB")
    void testChangePassword() {
        String oldPassword = " mySecretPassword#123 ";
        String newPassword = " newSecretPassword#456 ";

        // Wrong old password rejects
        assertThrows(IllegalArgumentException.class,
                () -> helper.userService.changePassword(sharedUser.getUserId(), "wrongOld", newPassword));

        // Valid change
        helper.userService.changePassword(sharedUser.getUserId(), oldPassword, newPassword);

        // Verify in DB that new password works and old password fails
        assertNull(helper.userService.login(sharedUser.getUsername(), oldPassword));
        assertNotNull(helper.userService.login(sharedUser.getUsername(), newPassword));

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.userService.changePassword(0, "old", "new"));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.changePassword(999999, "old", "new"));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.changePassword(sharedUser.getUserId(), null, "new"));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.changePassword(sharedUser.getUserId(), "old", ""));
    }

    // 4. assignRole(int, Role) and assignRole(int, RoleType)
    @Test
    @Order(5)
    @DisplayName("assignRole: updates role_id in HotelDB using Role and RoleType overloads")
    void testAssignRole() {
        // Assign using Role entity
        helper.userService.assignRole(sharedUser.getUserId(), managerRole);
        User reloadedManager = helper.userDAO.findById(sharedUser.getUserId());
        assertNotNull(reloadedManager.getRole());
        assertEquals(managerRole.getRoleId(), reloadedManager.getRole().getRoleId());

        // Assign using RoleType enum
        helper.userService.assignRole(sharedUser.getUserId(), RoleType.ADMINISTRATOR);
        User reloadedAdmin = helper.userDAO.findById(sharedUser.getUserId());
        assertNotNull(reloadedAdmin.getRole());
        assertEquals(adminRole.getRoleId(), reloadedAdmin.getRole().getRoleId());

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.userService.assignRole(0, managerRole));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.assignRole(sharedUser.getUserId(), (Role) null));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.assignRole(0, RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.assignRole(sharedUser.getUserId(), (RoleType) null));
    }

    // 5. setUserActive
    @Test
    @Order(6)
    @DisplayName("setUserActive: toggles isActive bit in HotelDB and prevents login when inactive")
    void testSetUserActive() {
        String currentPassword = " newSecretPassword#456 ";

        // Deactivate user
        helper.userService.setUserActive(sharedUser.getUserId(), false);
        User deactivated = helper.userDAO.findById(sharedUser.getUserId());
        assertFalse(deactivated.isActive());

        // Inactive user cannot log in
        assertNull(helper.userService.login(sharedUser.getUsername(), currentPassword));

        // Reactivate user
        helper.userService.setUserActive(sharedUser.getUserId(), true);
        User reactivated = helper.userDAO.findById(sharedUser.getUserId());
        assertTrue(reactivated.isActive());
        assertNotNull(helper.userService.login(sharedUser.getUsername(), currentPassword));

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.userService.setUserActive(0, true));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.setUserActive(999999, true));
    }

    // 6. updateUser
    @Test
    @Order(7)
    @DisplayName("updateUser: updates user fields in HotelDB and prevents username collisions")
    void testUpdateUser() {
        String newUsername = IntegrationTestHelper.unique("john_updated");
        User updatePayload = new User(newUsername, "hash", managerRole);
        updatePayload.setUserId(sharedUser.getUserId());
        updatePayload.setActive(true);

        User updated = helper.userService.updateUser(updatePayload);
        assertNotNull(updated);
        assertEquals(newUsername, updated.getUsername());
        sharedUser = updated;

        User reloaded = helper.userDAO.findById(sharedUser.getUserId());
        assertEquals(newUsername, reloaded.getUsername());

        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> helper.userService.updateUser(null));
        User invalidId = new User("u", "p", adminRole);
        invalidId.setUserId(0);
        assertThrows(IllegalArgumentException.class, () -> helper.userService.updateUser(invalidId));
        User ghost = new User("u", "p", adminRole);
        ghost.setUserId(999999);
        assertThrows(IllegalArgumentException.class, () -> helper.userService.updateUser(ghost));
    }

    // 7. getUserById, getUserByUsername, getAllUsers
    @Test
    @Order(8)
    @DisplayName("getUser lookups: retrieves users by ID, username, and all users from HotelDB")
    void testUserLookups() {
        User foundById = helper.userService.getUserById(sharedUser.getUserId());
        assertNotNull(foundById);

        User foundByName = helper.userService.getUserByUsername(sharedUser.getUsername());
        assertNotNull(foundByName);
        assertEquals(sharedUser.getUserId(), foundByName.getUserId());

        List<User> all = helper.userService.getAllUsers();
        assertNotNull(all);
        assertFalse(all.isEmpty());

        assertNull(helper.userService.getUserById(999999));
        assertNull(helper.userService.getUserByUsername(null));
        assertNull(helper.userService.getUserByUsername(""));
        assertNull(helper.userService.getUserByUsername("nonexistent_user_12345"));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.getUserById(0));
    }

    // 8. deleteUser
    @Test
    @Order(9)
    @DisplayName("deleteUser: blocks deletion when linked to Employee; deletes unlinked user in HotelDB")
    void testDeleteUser() {
        // Create an employee linked to a user via registerEmployeeWithUser
        String empUser = IntegrationTestHelper.unique("linked_u");
        String empEmail = IntegrationTestHelper.unique("linked_e") + "@hotel.com";
        Employee employee = new Employee("Test Emp Link", "01088888888", empEmail, "Desk", null, BigDecimal.TEN);
        Employee registered = helper.employeeService.registerEmployeeWithUser(employee, empUser, "password123", RoleType.MANAGER);
        assertNotNull(registered);
        assertNotNull(registered.getUser());
        int linkedUserId = registered.getUser().getUserId();
        helper.trackUser(linkedUserId);
        helper.trackEmployee(registered.getEmployeeId());

        // Deletion must be blocked because user is linked to an Employee
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.userService.deleteUser(linkedUserId));
        assertTrue(ex.getMessage().contains("active Employee record"));

        // Delete unlinked user (sharedUser) succeeds directly
        int sharedId = sharedUser.getUserId();
        helper.userService.deleteUser(sharedId);
        assertNull(helper.userDAO.findById(sharedId), "Shared user must be deleted from HotelDB");

        // Clean up linked employee (which cascades to its user in HotelDB)
        helper.employeeService.deleteEmployee(registered.getEmployeeId());
        assertNull(helper.employeeDAO.findById(registered.getEmployeeId()), "Employee deleted");
        assertNull(helper.userDAO.findById(linkedUserId), "Cascaded user deleted with employee");

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.userService.deleteUser(0));
        assertThrows(IllegalArgumentException.class, () -> helper.userService.deleteUser(999999));
    }
}
