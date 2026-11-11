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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceUnitTest {

    private FakeUserDAO fakeUserDAO;
    private FakeRoleDAO fakeRoleDAO;
    private FakeEmployeeDAO fakeEmployeeDAO;
    private UserService userService;

    private Role adminRole;
    private Role receptionistRole;

    @BeforeEach
    void setUp() {
        fakeUserDAO = new FakeUserDAO();
        fakeRoleDAO = new FakeRoleDAO();
        fakeEmployeeDAO = new FakeEmployeeDAO();
        userService = new UserService(fakeUserDAO, fakeRoleDAO, fakeEmployeeDAO);

        adminRole = new Role(1, RoleType.ADMINISTRATOR);
        fakeRoleDAO.save(adminRole);

        receptionistRole = new Role(2, RoleType.RECEPTIONIST);
        fakeRoleDAO.save(receptionistRole);
    }

    @Test
    @DisplayName("registerUser: successfully registers user with BCrypt hashed password and preserves whitespace in password")
    void testRegisterUser_Success() {
        String rawPassword = " mySecret Pass 123 ";
        User user = userService.registerUser("john_doe", rawPassword, RoleType.ADMINISTRATOR);

        assertNotNull(user);
        assertEquals("john_doe", user.getUsername());
        assertNotEquals(rawPassword, user.getPasswordHash(), "Plain password must never be stored");
        assertTrue(BCrypt.checkpw(rawPassword, user.getPasswordHash()), "BCrypt must verify exact untrimmed password");
        assertEquals(adminRole, user.getRole());
        assertTrue(user.isActive());
    }

    @Test
    @DisplayName("registerUser: rejects null or blank username, password, or null roleType")
    void testRegisterUser_ValidationErrors() {
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser(null, "pass", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser("", "pass", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser("   ", "pass", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser("user", null, RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser("user", "", RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.registerUser("user", "pass", null));
    }

    @Test
    @DisplayName("assignRole by RoleType: assigns role and validates unconfigured or null")
    void testAssignRole_RoleTypeOverload() {
        User user = userService.registerUser("david2", "password123", RoleType.RECEPTIONIST);

        userService.assignRole(user.getUserId(), RoleType.ADMINISTRATOR);
        assertEquals(adminRole, userService.getUserById(user.getUserId()).getRole());

        assertThrows(IllegalArgumentException.class, () -> userService.assignRole(0, RoleType.ADMINISTRATOR));
        assertThrows(IllegalArgumentException.class, () -> userService.assignRole(user.getUserId(), (RoleType) null));
        assertThrows(IllegalStateException.class, () -> userService.assignRole(user.getUserId(), RoleType.MANAGER));
    }

    @Test
    @DisplayName("updateUser: updates username, active status, and role; validates duplicate username")
    void testUpdateUser() {
        User user1 = userService.registerUser("user1", "pass1", RoleType.RECEPTIONIST);
        User user2 = userService.registerUser("user2", "pass2", RoleType.RECEPTIONIST);

        // Update user1's username and role
        User updatePayload = new User("user1_updated", "hash", adminRole);
        updatePayload.setUserId(user1.getUserId());
        updatePayload.setActive(false);

        User updated = userService.updateUser(updatePayload);
        assertEquals("user1_updated", updated.getUsername());
        assertFalse(updated.isActive());
        assertEquals(adminRole, updated.getRole());

        // Attempting to change user1's username to user2's username must fail
        User conflictPayload = new User("user2", "hash", adminRole);
        conflictPayload.setUserId(user1.getUserId());
        assertThrows(IllegalStateException.class, () -> userService.updateUser(conflictPayload));

        // Invalid update inputs
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(null));
        User invalidId = new User("u", "p", adminRole);
        invalidId.setUserId(0);
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(invalidId));
        User ghost = new User("u", "p", adminRole);
        ghost.setUserId(999);
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(ghost));
    }

    @Test
    @DisplayName("F-13: updateUser rejects null/blank username and invalid or nonexistent Role")
    void testUpdateUser_RejectsBlankUsernameAndInvalidOrNonexistentRole() {
        User user = userService.registerUser("valid_user", "pass1", RoleType.RECEPTIONIST);

        // Blank username must be rejected, not silently ignored
        User blankUsername = new User("valid_user", "hash", receptionistRole);
        blankUsername.setUserId(user.getUserId());
        blankUsername.setUsername("   ");
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(blankUsername));

        // Null username must be rejected
        User nullUsername = new User("valid_user", "hash", receptionistRole);
        nullUsername.setUserId(user.getUserId());
        nullUsername.setUsername(null);
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(nullUsername));

        // Transient role (roleId <= 0) must be rejected, not silently ignored
        Role transientRole = new Role(0, RoleType.ADMINISTRATOR);
        User transientRoleUpdate = new User("valid_user", "hash", transientRole);
        transientRoleUpdate.setUserId(user.getUserId());
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(transientRoleUpdate));

        // Negative roleId must be rejected
        Role negativeRole = new Role(-1, RoleType.ADMINISTRATOR);
        User negativeRoleUpdate = new User("valid_user", "hash", negativeRole);
        negativeRoleUpdate.setUserId(user.getUserId());
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(negativeRoleUpdate));

        // Nonexistent roleId must be rejected
        Role ghostRole = new Role(999, RoleType.ADMINISTRATOR);
        User ghostRoleUpdate = new User("valid_user", "hash", ghostRole);
        ghostRoleUpdate.setUserId(user.getUserId());
        assertThrows(IllegalArgumentException.class, () -> userService.updateUser(ghostRoleUpdate));

        // Verify original user state was not corrupted
        User unchanged = userService.getUserById(user.getUserId());
        assertEquals("valid_user", unchanged.getUsername());
        assertEquals(receptionistRole, unchanged.getRole());
    }

    @Test
    @DisplayName("getUserById, getUserByUsername, getAllUsers: validations")
    void testGetUsers_Validations() {
        User user = userService.registerUser("lookup_user", "pass", RoleType.ADMINISTRATOR);

        assertEquals(user, userService.getUserById(user.getUserId()));
        assertNull(userService.getUserById(999));
        assertThrows(IllegalArgumentException.class, () -> userService.getUserById(0));
        assertThrows(IllegalArgumentException.class, () -> userService.getUserById(-1));

        assertEquals(user, userService.getUserByUsername("lookup_user"));
        assertEquals(user, userService.getUserByUsername("LOOKUP_USER"));
        assertNull(userService.getUserByUsername(null));
        assertNull(userService.getUserByUsername(""));
        assertNull(userService.getUserByUsername("non_existent"));

        assertEquals(1, userService.getAllUsers().size());
    }

    @Test
    @DisplayName("changePassword and setUserActive: validation of invalid IDs")
    void testChangePasswordAndActive_Validations() {
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(0, "old", "new"));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(-1, "old", "new"));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(999, "old", "new"));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(1, null, "new"));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(1, "", "new"));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(1, "old", null));
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(1, "old", ""));

        assertThrows(IllegalArgumentException.class, () -> userService.setUserActive(0, true));
        assertThrows(IllegalArgumentException.class, () -> userService.setUserActive(-1, true));
        assertThrows(IllegalArgumentException.class, () -> userService.setUserActive(999, true));
    }

    @Test
    @DisplayName("deleteUser: rejects non-positive and non-existent IDs")
    void testDeleteUser_InvalidIds() {
        assertThrows(IllegalArgumentException.class, () -> userService.deleteUser(0));
        assertThrows(IllegalArgumentException.class, () -> userService.deleteUser(-1));
        assertThrows(IllegalArgumentException.class, () -> userService.deleteUser(999));
    }
    void testRegisterUser_DuplicateUsername_Rejection() {
        userService.registerUser("john_doe", "password123", RoleType.ADMINISTRATOR);

        IllegalStateException ex1 = assertThrows(IllegalStateException.class,
                () -> userService.registerUser("john_doe", "otherPassword", RoleType.RECEPTIONIST));
        assertTrue(ex1.getMessage().contains("already taken"));

        IllegalStateException ex2 = assertThrows(IllegalStateException.class,
                () -> userService.registerUser("JOHN_DOE", "otherPassword", RoleType.RECEPTIONIST));
        assertTrue(ex2.getMessage().contains("already taken"));
    }

    @Test
    @DisplayName("registerUser: rejects unconfigured RoleType without auto-creating it")
    void testRegisterUser_RejectsUnconfiguredRole() {
        // MANAGER role is not in fakeRoleDAO
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> userService.registerUser("new_user", "password123", RoleType.MANAGER));
        assertTrue(ex.getMessage().contains("not configured in the system"));
    }

    @Test
    @DisplayName("login: successfully authenticates valid credentials and rejects bad password")
    void testLogin_SuccessAndFailure() {
        String exactPassword = " Secure Password! ";
        userService.registerUser("alice", exactPassword, RoleType.ADMINISTRATOR);

        // Success
        User authenticated = userService.login("alice", exactPassword);
        assertNotNull(authenticated);
        assertEquals("alice", authenticated.getUsername());

        // Case-insensitive username login
        User caseInsensitive = userService.login("ALICE", exactPassword);
        assertNotNull(caseInsensitive);

        // Wrong password
        assertNull(userService.login("alice", "WrongPassword"));

        // Trimmed password when original had whitespace must fail (whitespace preservation)
        assertNull(userService.login("alice", exactPassword.trim()));

        // Null checks
        assertNull(userService.login(null, exactPassword));
        assertNull(userService.login("alice", null));
    }

    @Test
    @DisplayName("login: rejects inactive user even with correct password")
    void testLogin_InactiveUser_ReturnsNull() {
        User user = userService.registerUser("bob", "password", RoleType.RECEPTIONIST);
        userService.setUserActive(user.getUserId(), false);

        assertNull(userService.login("bob", "password"));
    }

    @Test
    @DisplayName("changePassword: updates password using BCrypt and rejects incorrect old password")
    void testChangePassword() {
        User user = userService.registerUser("carol", "oldSecret#1", RoleType.RECEPTIONIST);

        // Wrong old password rejects
        assertThrows(IllegalArgumentException.class,
                () -> userService.changePassword(user.getUserId(), "wrongOld", "newSecret#2"));

        // Valid change
        userService.changePassword(user.getUserId(), "oldSecret#1", "newSecret#2");

        // Old password no longer works
        assertNull(userService.login("carol", "oldSecret#1"));

        // New password works
        assertNotNull(userService.login("carol", "newSecret#2"));
    }

    @Test
    @DisplayName("assignRole: rejects non-persisted Role and accepts persisted Role")
    void testAssignRole_Validation() {
        User user = userService.registerUser("david", "password123", RoleType.RECEPTIONIST);

        // Non-persisted role (id <= 0)
        Role transientRole = new Role(RoleType.ADMINISTRATOR);
        transientRole.setRoleId(0);
        assertThrows(IllegalArgumentException.class, () -> userService.assignRole(user.getUserId(), transientRole));

        // Non-existent role ID
        Role ghostRole = new Role(RoleType.ADMINISTRATOR);
        ghostRole.setRoleId(999);
        assertThrows(IllegalArgumentException.class, () -> userService.assignRole(user.getUserId(), ghostRole));

        // Valid persisted role
        userService.assignRole(user.getUserId(), adminRole);
        assertEquals(adminRole, userService.getUserById(user.getUserId()).getRole());
    }

    @Test
    @DisplayName("deleteUser: rejects deletion when User is linked to an Employee")
    void testDeleteUser_RejectsWhenLinkedToEmployee() {
        User user = userService.registerUser("emma", "password123", RoleType.RECEPTIONIST);

        Employee employee = new Employee("Emma Employee", "1234567890", "emma@hotel.com", "Receptionist", null, null, user);
        employee.setEmployeeId(10);
        fakeEmployeeDAO.save(employee);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> userService.deleteUser(user.getUserId()));
        assertTrue(ex.getMessage().contains("associated with an active Employee record"));
        assertNotNull(userService.getUserById(user.getUserId()));
    }

    @Test
    @DisplayName("deleteUser: succeeds when User is not linked to any Employee")
    void testDeleteUser_SucceedsWhenUnlinked() {
        User user = userService.registerUser("frank", "password123", RoleType.RECEPTIONIST);

        userService.deleteUser(user.getUserId());
        assertNull(userService.getUserById(user.getUserId()));
    }

    // ================= Test Doubles =================

    private static class FakeUserDAO implements IUserDAO {
        private final Map<Integer, User> db = new HashMap<>();
        private int sequence = 1;

        @Override
        public void save(User entity) {
            entity.setUserId(sequence++);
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
            return db.values().stream()
                    .filter(u -> u.getRole() != null && u.getRole().getRoleId() == roleId)
                    .count();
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

    private static class FakeEmployeeDAO implements IEmployeeDAO {
        private final Map<Integer, Employee> db = new HashMap<>();
        private int sequence = 1;

        @Override
        public void save(Employee entity) {
            if (entity.getEmployeeId() <= 0) {
                entity.setEmployeeId(sequence++);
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
            db.remove(id);
        }

        @Override
        public Employee findByEmail(String email) {
            return null;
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
            return false;
        }

        @Override
        public boolean existsByPhone(String phone, int excludeEmployeeId) {
            return false;
        }
    }
}

