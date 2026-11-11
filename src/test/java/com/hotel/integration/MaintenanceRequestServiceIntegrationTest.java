package com.hotel.integration;

import com.hotel.Idao.IMaintenanceRequestDAO;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Read-Only Integration Tests for MaintenanceRequest against SQL Server (HotelDB).
 * Strictly read-only queries with strengthened predicate checks and safe non-existent boundaries.
 * Disabled until explicit database connection authorization is granted.
 */
@Disabled("Integration tests connecting to HotelDB require explicit database authorization before execution.")
public class MaintenanceRequestServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static IMaintenanceRequestDAO requestDAO;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
        requestDAO = helper.maintenanceRequestDAO;
    }

    @Test
    @DisplayName("Read-only: findById with non-existent negative ID returns null")
    void testFindById_NonExistent_ReturnsNull() {
        MaintenanceRequest req = requestDAO.findById(-999999);
        assertNull(req, "Non-existent request ID must return null");
    }

    @Test
    @DisplayName("Read-only: findByRoomId with non-existent negative ID returns empty list")
    void testFindByRoomId_NonExistentRoom_ReturnsEmptyList() {
        List<MaintenanceRequest> requests = requestDAO.findByRoomId(-999999);
        assertNotNull(requests, "Result list must not be null");
        assertTrue(requests.isEmpty(), "Non-existent room must return empty request list");
    }

    @Test
    @DisplayName("Read-only: findByEmployeeId with non-existent negative ID returns empty list")
    void testFindByEmployeeId_NonExistentEmployee_ReturnsEmptyList() {
        List<MaintenanceRequest> requests = requestDAO.findByEmployeeId(-999999);
        assertNotNull(requests, "Result list must not be null");
        assertTrue(requests.isEmpty(), "Non-existent employee must return empty request list");
    }

    @Test
    @DisplayName("Read-only: existsByRoomId with negative ID returns false")
    void testExistsByRoomId_NegativeId_ReturnsFalse() {
        boolean exists = requestDAO.existsByRoomId(-999999);
        assertFalse(exists, "Negative room ID must not exist");
    }

    @Test
    @DisplayName("Read-only: existsByEmployeeId with negative ID returns false")
    void testExistsByEmployeeId_NegativeId_ReturnsFalse() {
        boolean exists = requestDAO.existsByEmployeeId(-999999);
        assertFalse(exists, "Negative employee ID must not exist");
    }

    @Test
    @DisplayName("Read-only: findByPriority predicate verification on all returned records")
    void testFindByPriority_PredicateVerification() {
        List<MaintenanceRequest> urgentRequests = requestDAO.findByPriority(Priority.URGENT);
        assertNotNull(urgentRequests, "Result list must not be null");
        for (MaintenanceRequest req : urgentRequests) {
            assertEquals(Priority.URGENT, req.getPriority(),
                    "Every request in result must have URGENT priority");
        }
    }

    @Test
    @DisplayName("Read-only: findByStatus predicate verification on all returned records")
    void testFindByStatus_PredicateVerification() {
        List<MaintenanceRequest> resolvedRequests = requestDAO.findByStatus(MaintenanceStatus.RESOLVED);
        assertNotNull(resolvedRequests, "Result list must not be null");
        for (MaintenanceRequest req : resolvedRequests) {
            assertEquals(MaintenanceStatus.RESOLVED, req.getStatus(),
                    "Every request in result must have RESOLVED status");
        }
    }
}

