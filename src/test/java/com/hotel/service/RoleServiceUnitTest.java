package com.hotel.service;

import com.hotel.Idao.IRoleDAO;
import com.hotel.model.Role;
import com.hotel.model.enums.RoleType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RoleServiceUnitTest {

    private FakeRoleDAO fakeRoleDAO;
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        fakeRoleDAO = new FakeRoleDAO();
        roleService = new RoleService(fakeRoleDAO);
    }

    @Test
    @DisplayName("createRole: persists new role and rejects duplicate RoleType")
    void testCreateRole() {
        Role role1 = new Role(RoleType.ADMINISTRATOR);
        roleService.createRole(role1);

        assertEquals(1, fakeRoleDAO.findAll().size());

        Role duplicate = new Role(RoleType.ADMINISTRATOR);
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roleService.createRole(duplicate));
        assertTrue(ex.getMessage().contains("already exists"));

        assertThrows(IllegalArgumentException.class, () -> roleService.createRole(null));
        assertThrows(IllegalArgumentException.class, () -> roleService.createRole(new Role()));
    }

    @Test
    @DisplayName("getRoleById, getRoleByType, getAllRoles: retrieval and validation")
    void testRetrievalsAndValidation() {
        Role role = new Role(1, RoleType.ADMINISTRATOR);
        fakeRoleDAO.save(role);

        assertEquals(role, roleService.getRoleById(1));
        assertNull(roleService.getRoleById(999));
        assertThrows(IllegalArgumentException.class, () -> roleService.getRoleById(0));
        assertThrows(IllegalArgumentException.class, () -> roleService.getRoleById(-1));

        assertEquals(role, roleService.getRoleByType(RoleType.ADMINISTRATOR));
        assertNull(roleService.getRoleByType(null));
        assertNull(roleService.getRoleByType(RoleType.MANAGER));

        assertEquals(1, roleService.getAllRoles().size());
    }

    @Test
    @DisplayName("getOrCreateRole: retrieves existing or creates new and validates null")
    void testGetOrCreateRole() {
        assertThrows(IllegalArgumentException.class, () -> roleService.getOrCreateRole(null));

        Role created = roleService.getOrCreateRole(RoleType.MANAGER);
        assertNotNull(created);
        assertEquals(RoleType.MANAGER, created.getRoleType());

        Role fetched = roleService.getOrCreateRole(RoleType.MANAGER);
        assertSame(created, fetched);
    }

    @Test
    @DisplayName("deleteRole: validates invalid and non-existent IDs")
    void testDeleteRole_Validation() {
        assertThrows(IllegalArgumentException.class, () -> roleService.deleteRole(0));
        assertThrows(IllegalArgumentException.class, () -> roleService.deleteRole(-1));
        assertThrows(IllegalArgumentException.class, () -> roleService.deleteRole(999));
    }

    @Test
    @DisplayName("deleteRole: rejects deletion when Users are assigned to the Role")
    void testDeleteRole_RejectsWhenUsersAssigned() {
        Role role = new Role(1, RoleType.RECEPTIONIST);
        fakeRoleDAO.save(role);
        fakeRoleDAO.assignedUserCount = 3; // 3 users hold this role

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> roleService.deleteRole(1));
        assertTrue(ex.getMessage().contains("users are assigned to it"));
        assertNotNull(fakeRoleDAO.findById(1));
    }

    @Test
    @DisplayName("deleteRole: succeeds when no Users are assigned")
    void testDeleteRole_SucceedsWhenNoUsersAssigned() {
        Role role = new Role(2, RoleType.HOUSEKEEPING);
        fakeRoleDAO.save(role);
        fakeRoleDAO.assignedUserCount = 0;

        roleService.deleteRole(2);
        assertNull(fakeRoleDAO.findById(2));
    }

    @Test
    @DisplayName("Role: equals and hashCode are immutable and based on natural business key (RoleType)")
    void testRole_EqualsAndHashCode() {
        Role transientRole = new Role(RoleType.ADMINISTRATOR);
        Role persistedRole = new Role(10, RoleType.ADMINISTRATOR);
        Role otherRole = new Role(RoleType.MANAGER);

        assertEquals(transientRole, persistedRole, "Roles with identical RoleType must be equal regardless of ID");
        assertEquals(transientRole.hashCode(), persistedRole.hashCode(), "HashCodes must match for identical RoleType");
        assertNotEquals(transientRole, otherRole);

        // Role with null roleType
        Role nullRole1 = new Role();
        Role nullRole2 = new Role();
        assertNotEquals(nullRole1, nullRole2, "Distinct uninitialized roles must not be equal");
    }

    @Test
    @DisplayName("getPermissions: returns correct permissions list based on RoleType")
    void testGetPermissions() {
        List<String> adminPerms = roleService.getPermissionsForRole(RoleType.ADMINISTRATOR);
        assertTrue(adminPerms.contains("ALL_PERMISSIONS"));
        assertTrue(adminPerms.contains("MANAGE_USERS"));

        List<String> receptionPerms = roleService.getPermissionsForRole(RoleType.RECEPTIONIST);
        assertTrue(receptionPerms.contains("CHECK_IN"));
        assertFalse(receptionPerms.contains("ALL_PERMISSIONS"));

        Role role = new Role(RoleType.RECEPTIONIST);
        assertTrue(role.hasPermission("CHECK_IN"));
        assertTrue(role.hasPermission("check_in")); // case-insensitive check
        assertFalse(role.hasPermission("MANAGE_USERS"));
    }

    // ================= Test Doubles =================

    private static class FakeRoleDAO implements IRoleDAO {
        private final Map<Integer, Role> db = new HashMap<>();
        private int sequence = 1;
        long assignedUserCount = 0;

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
            return assignedUserCount;
        }
    }
}

