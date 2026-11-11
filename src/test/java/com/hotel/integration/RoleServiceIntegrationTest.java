package com.hotel.integration;

import com.hotel.model.Role;
import com.hotel.model.User;
import com.hotel.model.enums.RoleType;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real Database Integration Tests for RoleService against SQL Server (HotelDB).
 * Tests all 7 public methods with real database persistence and Hibernate transactions.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RoleServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static Role sharedRole;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
    }

    @AfterAll
    static void cleanup() {
        helper.safeCleanup();
    }

    // 1. getOrCreateRole and createRole
    @Test
    @Order(1)
    @DisplayName("getOrCreateRole: creates and persists Role in HotelDB, then retrieves idempotently")
    void testGetOrCreateRole() {
        Role role = helper.roleService.getOrCreateRole(RoleType.ACCOUNTANT);
        assertNotNull(role);
        assertTrue(role.getRoleId() > 0, "Persisted Role must have positive ID in HotelDB");
        assertEquals(RoleType.ACCOUNTANT, role.getRoleType());
        helper.trackRole(role.getRoleId());
        sharedRole = role;

        // Idempotent second call
        Role fetchedAgain = helper.roleService.getOrCreateRole(RoleType.ACCOUNTANT);
        assertNotNull(fetchedAgain);
        assertEquals(role.getRoleId(), fetchedAgain.getRoleId());

        assertThrows(IllegalArgumentException.class, () -> helper.roleService.getOrCreateRole(null));
    }

    @Test
    @Order(2)
    @DisplayName("createRole: rejects duplicate RoleType in HotelDB and validates null inputs")
    void testCreateRole_DuplicateAndValidations() {
        Role duplicate = new Role(RoleType.ACCOUNTANT);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.roleService.createRole(duplicate));
        assertTrue(ex.getMessage().contains("already exists"));

        assertThrows(IllegalArgumentException.class, () -> helper.roleService.createRole(null));
        assertThrows(IllegalArgumentException.class, () -> helper.roleService.createRole(new Role()));
    }

    // 2. getRoleById
    @Test
    @Order(3)
    @DisplayName("getRoleById: retrieves Role from HotelDB and validates positive ID")
    void testGetRoleById() {
        Role found = helper.roleService.getRoleById(sharedRole.getRoleId());
        assertNotNull(found);
        assertEquals(RoleType.ACCOUNTANT, found.getRoleType());

        assertNull(helper.roleService.getRoleById(999999));
        assertThrows(IllegalArgumentException.class, () -> helper.roleService.getRoleById(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roleService.getRoleById(-1));
    }

    // 3. getRoleByType
    @Test
    @Order(4)
    @DisplayName("getRoleByType: retrieves Role by RoleType enum from HotelDB")
    void testGetRoleByType() {
        Role found = helper.roleService.getRoleByType(RoleType.ACCOUNTANT);
        assertNotNull(found);
        assertEquals(sharedRole.getRoleId(), found.getRoleId());

        assertNull(helper.roleService.getRoleByType(null));
        assertNull(helper.roleService.getRoleByType(RoleType.HOUSEKEEPING));
    }

    // 4. getAllRoles
    @Test
    @Order(5)
    @DisplayName("getAllRoles: retrieves all Roles from HotelDB")
    void testGetAllRoles() {
        List<Role> all = helper.roleService.getAllRoles();
        assertNotNull(all);
        assertFalse(all.isEmpty());
        assertTrue(all.stream().anyMatch(r -> r.getRoleId() == sharedRole.getRoleId()));
    }

    // 5. getPermissionsForRole
    @Test
    @Order(6)
    @DisplayName("getPermissionsForRole: returns permissions mapped to RoleType")
    void testGetPermissionsForRole() {
        List<String> perms = helper.roleService.getPermissionsForRole(RoleType.ACCOUNTANT);
        assertNotNull(perms);
        assertTrue(perms.contains("PROCESS_PAYMENTS"));
        assertTrue(perms.contains("VIEW_BOOKINGS"));

        List<String> nullPerms = helper.roleService.getPermissionsForRole(null);
        assertNotNull(nullPerms);
        assertTrue(nullPerms.isEmpty());
    }

    // 6. deleteRole
    @Test
    @Order(7)
    @DisplayName("deleteRole: blocks deletion when users are assigned; deletes successfully when unreferenced")
    void testDeleteRole() {
        // Create Housekeeping role for deletion test
        Role hkRole = helper.roleService.getOrCreateRole(RoleType.HOUSEKEEPING);
        helper.trackRole(hkRole.getRoleId());

        // Assign to a test User
        String username = IntegrationTestHelper.unique("HKUser");
        User user = new User(username, "hash12345", hkRole);
        helper.userDAO.save(user);
        helper.trackUser(user.getUserId());

        // Deletion must be blocked because user is assigned
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.roleService.deleteRole(hkRole.getRoleId()));
        assertTrue(ex.getMessage().contains("users are assigned to it"));

        // Delete user first
        helper.userDAO.deleteById(user.getUserId());

        // Now deletion of role succeeds
        helper.roleService.deleteRole(hkRole.getRoleId());
        assertNull(helper.roleDAO.findById(hkRole.getRoleId()), "Role must be deleted from HotelDB");

        // Invalid IDs
        assertThrows(IllegalArgumentException.class, () -> helper.roleService.deleteRole(0));
        assertThrows(IllegalArgumentException.class, () -> helper.roleService.deleteRole(999999));
    }
}

