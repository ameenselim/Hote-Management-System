package com.hotel.integration;

import com.hotel.Idao.IHousekeepingTaskDAO;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.enums.CleaningStatus;
import org.junit.jupiter.api.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Read-Only Integration Tests for HousekeepingTask against SQL Server (HotelDB).
 * Strictly read-only queries with strengthened predicate checks and safe non-existent boundaries.
 * Disabled until explicit database connection authorization is granted.
 */
@Disabled("Integration tests connecting to HotelDB require explicit database authorization before execution.")
public class HousekeepingTaskServiceIntegrationTest {

    private static IntegrationTestHelper helper;
    private static IHousekeepingTaskDAO taskDAO;

    @BeforeAll
    static void init() {
        helper = new IntegrationTestHelper();
        taskDAO = helper.housekeepingTaskDAO;
    }

    @Test
    @DisplayName("Read-only: findById with non-existent negative ID returns null")
    void testFindById_NonExistent_ReturnsNull() {
        HousekeepingTask task = taskDAO.findById(-999999);
        assertNull(task, "Non-existent task ID must return null");
    }

    @Test
    @DisplayName("Read-only: findByRoomId with non-existent negative ID returns empty list")
    void testFindByRoomId_NonExistentRoom_ReturnsEmptyList() {
        List<HousekeepingTask> tasks = taskDAO.findByRoomId(-999999);
        assertNotNull(tasks, "Result list must not be null");
        assertTrue(tasks.isEmpty(), "Non-existent room must return empty task list");
    }

    @Test
    @DisplayName("Read-only: findByEmployeeId with non-existent negative ID returns empty list")
    void testFindByEmployeeId_NonExistentEmployee_ReturnsEmptyList() {
        List<HousekeepingTask> tasks = taskDAO.findByEmployeeId(-999999);
        assertNotNull(tasks, "Result list must not be null");
        assertTrue(tasks.isEmpty(), "Non-existent employee must return empty task list");
    }

    @Test
    @DisplayName("Read-only: existsByRoomId with negative ID returns false")
    void testExistsByRoomId_NegativeId_ReturnsFalse() {
        boolean exists = taskDAO.existsByRoomId(-999999);
        assertFalse(exists, "Negative room ID must not exist");
    }

    @Test
    @DisplayName("Read-only: existsByEmployeeId with negative ID returns false")
    void testExistsByEmployeeId_NegativeId_ReturnsFalse() {
        boolean exists = taskDAO.existsByEmployeeId(-999999);
        assertFalse(exists, "Negative employee ID must not exist");
    }

    @Test
    @DisplayName("Read-only: findByStatus predicate verification on all returned records")
    void testFindByStatus_PredicateVerification() {
        List<HousekeepingTask> dirtyTasks = taskDAO.findByStatus(CleaningStatus.DIRTY);
        assertNotNull(dirtyTasks, "Result list must not be null");
        for (HousekeepingTask task : dirtyTasks) {
            assertEquals(CleaningStatus.DIRTY, task.getCleaningStatus(),
                    "Every task in result must have DIRTY status");
        }
    }
}

