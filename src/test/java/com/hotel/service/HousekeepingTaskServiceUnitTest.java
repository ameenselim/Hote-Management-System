package com.hotel.service;

import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Employee;
import com.hotel.model.HousekeepingTask;
import com.hotel.model.Role;
import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.model.enums.CleaningStatus;
import com.hotel.model.enums.RoleType;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class HousekeepingTaskServiceUnitTest {

    private FakeHousekeepingTaskDAO fakeTaskDAO;
    private FakeGenericDAO<Room> fakeRoomDAO;
    private FakeEmployeeDAO fakeEmployeeDAO;
    private HousekeepingTaskService taskService;

    private Room room101;
    private Employee housekeeper;
    private Employee maintenanceWorker;
    private Employee inactiveHousekeeper;

    @BeforeEach
    void setUp() {
        fakeTaskDAO = new FakeHousekeepingTaskDAO();
        fakeRoomDAO = new FakeGenericDAO<>();
        fakeEmployeeDAO = new FakeEmployeeDAO();

        taskService = new HousekeepingTaskService(fakeTaskDAO, fakeRoomDAO, fakeEmployeeDAO);

        // Setup test room
        room101 = new Room("101", 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE);
        room101.setRoomId(101);
        fakeRoomDAO.save(room101);

        // Setup housekeeper employee with active user & HOUSEKEEPING role
        Role housekeepingRole = new Role(1, RoleType.HOUSEKEEPING);
        User user1 = new User("housekeeper1", "hashed_pwd", housekeepingRole, true);
        user1.setUserId(11);
        housekeeper = new Employee("Alice Cleaner", "0101111111", "alice@hotel.com", "Housekeeper", LocalDate.now(), BigDecimal.valueOf(1000.00), user1);
        housekeeper.setEmployeeId(1);
        fakeEmployeeDAO.save(housekeeper);

        // Setup maintenance employee with active user & MAINTENANCE role
        Role maintenanceRole = new Role(2, RoleType.MAINTENANCE);
        User user2 = new User("maintainer1", "hashed_pwd", maintenanceRole, true);
        user2.setUserId(12);
        maintenanceWorker = new Employee("Bob Fixer", "0102222222", "bob@hotel.com", "Technician", LocalDate.now(), BigDecimal.valueOf(1200.00), user2);
        maintenanceWorker.setEmployeeId(2);
        fakeEmployeeDAO.save(maintenanceWorker);

        // Setup inactive housekeeper
        User user3 = new User("housekeeper2", "hashed_pwd", housekeepingRole, false);
        user3.setUserId(13);
        inactiveHousekeeper = new Employee("Charlie Idle", "0103333333", "charlie@hotel.com", "Housekeeper", LocalDate.now(), BigDecimal.valueOf(1000.00), user3);
        inactiveHousekeeper.setEmployeeId(3);
        fakeEmployeeDAO.save(inactiveHousekeeper);
    }

    // ================= 1. Creation Tests =================

    @Test
    @DisplayName("createTask: valid room creates task with DIRTY status")
    void testCreateTask_Success() {
        HousekeepingTask task = taskService.createTask(101);
        assertNotNull(task);
        assertTrue(task.getTaskId() > 0);
        assertEquals(CleaningStatus.DIRTY, task.getCleaningStatus());
        assertSame(room101, task.getRoom());
        assertNull(task.getAssignedEmployee());
        assertNull(task.getAssignedDate());
        assertNull(task.getCompletedDate());
    }

    @Test
    @DisplayName("createTask: non-existent room throws IllegalArgumentException")
    void testCreateTask_NonExistentRoom() {
        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(999));
    }

    @Test
    @DisplayName("createTask: negative or zero room ID throws IllegalArgumentException")
    void testCreateTask_InvalidRoomId() {
        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(-5));
    }

    @Test
    @DisplayName("createTask: with assigned eligible housekeeper succeeds")
    void testCreateTask_WithAssignedEmployee_Success() {
        LocalDate assignDate = LocalDate.now();
        HousekeepingTask task = taskService.createTask(101, 1, assignDate);

        assertNotNull(task);
        assertEquals(CleaningStatus.DIRTY, task.getCleaningStatus());
        assertSame(housekeeper, task.getAssignedEmployee());
        assertEquals(assignDate, task.getAssignedDate());
    }

    @Test
    @DisplayName("createTask: with non-existent employee throws IllegalArgumentException")
    void testCreateTask_WithNonExistentEmployee() {
        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(101, 999, LocalDate.now()));
    }

    @Test
    @DisplayName("createTask: with inactive user throws IllegalStateException")
    void testCreateTask_WithInactiveUser() {
        assertThrows(IllegalStateException.class, () -> taskService.createTask(101, 3, LocalDate.now()));
    }

    @Test
    @DisplayName("createTask: with non-housekeeping role throws IllegalArgumentException")
    void testCreateTask_WithWrongRole() {
        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(101, 2, LocalDate.now()));
    }

    // ================= 2. Employee Assignment & Reassignment Tests =================

    @Test
    @DisplayName("assignEmployee: when DIRTY succeeds and records assignment date")
    void testAssignEmployee_WhenDirty_Success() {
        HousekeepingTask task = taskService.createTask(101);
        LocalDate assignDate = LocalDate.now();
        taskService.assignEmployee(task.getTaskId(), 1, assignDate);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertSame(housekeeper, updated.getAssignedEmployee());
        assertEquals(assignDate, updated.getAssignedDate());
    }

    @Test
    @DisplayName("assignEmployee: when CLEANING succeeds (reassignment)")
    void testAssignEmployee_WhenCleaning_Success() {
        HousekeepingTask task = taskService.createTask(101, 1, LocalDate.now());
        taskService.startCleaning(task.getTaskId());

        // Reassign to another housekeeper
        User user4 = new User("housekeeper4", "pwd", new Role(3, RoleType.HOUSEKEEPING), true);
        Employee housekeeper2 = new Employee("Dan Cleaner", "0104444444", "dan@hotel.com", "Housekeeper", LocalDate.now(), BigDecimal.valueOf(1000.00), user4);
        housekeeper2.setEmployeeId(4);
        fakeEmployeeDAO.save(housekeeper2);

        LocalDate reassignDate = LocalDate.now().plusDays(1);
        taskService.assignEmployee(task.getTaskId(), 4, reassignDate);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertSame(housekeeper2, updated.getAssignedEmployee());
        assertEquals(reassignDate, updated.getAssignedDate());
    }

    @Test
    @DisplayName("assignEmployee: rejects assignment when task is already CLEAN")
    void testAssignEmployee_RejectsWhenClean() {
        HousekeepingTask task = taskService.createTask(101, 1, LocalDate.now());
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());

        assertThrows(IllegalStateException.class, () -> taskService.assignEmployee(task.getTaskId(), 1, LocalDate.now()));
    }

    @Test
    @DisplayName("assignEmployee: rejects assignment when task is INSPECTED")
    void testAssignEmployee_RejectsWhenInspected() {
        HousekeepingTask task = taskService.createTask(101, 1, LocalDate.now());
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());
        taskService.markInspected(task.getTaskId());

        assertThrows(IllegalStateException.class, () -> taskService.assignEmployee(task.getTaskId(), 1, LocalDate.now()));
    }

    @Test
    @DisplayName("assignEmployee: null assignedDate defaults to current date")
    void testAssignEmployee_NullDate_DefaultsToToday() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.assignEmployee(task.getTaskId(), 1, null);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(LocalDate.now(), updated.getAssignedDate());
    }

    // ================= 3. Status Transition Operations =================

    @Test
    @DisplayName("startCleaning: from DIRTY transitions to CLEANING")
    void testStartCleaning_FromDirty_Success() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(CleaningStatus.CLEANING, updated.getCleaningStatus());
    }

    @Test
    @DisplayName("startCleaning: rejects starting from CLEANING, CLEAN, or INSPECTED")
    void testStartCleaning_FromInvalidStatus_ThrowsException() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());

        assertThrows(IllegalStateException.class, () -> taskService.startCleaning(task.getTaskId()));

        taskService.markClean(task.getTaskId(), LocalDate.now());
        assertThrows(IllegalStateException.class, () -> taskService.startCleaning(task.getTaskId()));

        taskService.markInspected(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.startCleaning(task.getTaskId()));
    }

    @Test
    @DisplayName("markClean: from CLEANING transitions to CLEAN and records completedDate")
    void testMarkClean_FromCleaning_Success() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());

        LocalDate completedDate = LocalDate.now();
        taskService.markClean(task.getTaskId(), completedDate);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(CleaningStatus.CLEAN, updated.getCleaningStatus());
        assertEquals(completedDate, updated.getCompletedDate());
    }

    @Test
    @DisplayName("markClean: rejects marking clean from DIRTY, CLEAN, or INSPECTED")
    void testMarkClean_FromInvalidStatus_ThrowsException() {
        HousekeepingTask task = taskService.createTask(101);
        assertThrows(IllegalStateException.class, () -> taskService.markClean(task.getTaskId(), LocalDate.now()));

        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());

        assertThrows(IllegalStateException.class, () -> taskService.markClean(task.getTaskId(), LocalDate.now()));

        taskService.markInspected(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.markClean(task.getTaskId(), LocalDate.now()));
    }

    @Test
    @DisplayName("markInspected: from CLEAN transitions to INSPECTED (terminal state)")
    void testMarkInspected_FromClean_Success() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());

        taskService.markInspected(task.getTaskId());

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(CleaningStatus.INSPECTED, updated.getCleaningStatus());
    }

    @Test
    @DisplayName("markInspected: rejects inspecting from DIRTY or CLEANING")
    void testMarkInspected_FromInvalidStatus_ThrowsException() {
        HousekeepingTask task = taskService.createTask(101);
        assertThrows(IllegalStateException.class, () -> taskService.markInspected(task.getTaskId()));

        taskService.startCleaning(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.markInspected(task.getTaskId()));
    }

    // ================= 4. Terminal State & Failed Inspection Restart =================

    @Test
    @DisplayName("restartCleaningCycle: from INSPECTED creates a new task and preserves the original")
    void testRestartCleaningCycle_FromInspected_Success() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());
        taskService.markInspected(task.getTaskId());

        HousekeepingTask restartTask = taskService.restartCleaningCycle(task.getTaskId());
        assertNotNull(restartTask);
        assertNotEquals(task.getTaskId(), restartTask.getTaskId());
        assertEquals(CleaningStatus.DIRTY, restartTask.getCleaningStatus());
        assertSame(room101, restartTask.getRoom());

        // Verify the original task remains permanently preserved in INSPECTED state
        HousekeepingTask original = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(CleaningStatus.INSPECTED, original.getCleaningStatus());
    }

    @Test
    @DisplayName("restartCleaningCycle: throws IllegalStateException if current task is not INSPECTED")
    void testRestartCleaningCycle_NonInspected_ThrowsException() {
        HousekeepingTask task = taskService.createTask(101);
        assertThrows(IllegalStateException.class, () -> taskService.restartCleaningCycle(task.getTaskId()));

        taskService.startCleaning(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.restartCleaningCycle(task.getTaskId()));
    }

    // ================= 5. General updateTaskStatus Validations =================

    @Test
    @DisplayName("updateTaskStatus: valid forward progression succeeds")
    void testUpdateTaskStatus_ValidProgression() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.CLEANING);
        assertEquals(CleaningStatus.CLEANING, taskService.getTaskById(task.getTaskId()).orElseThrow().getCleaningStatus());

        taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.CLEAN);
        assertEquals(CleaningStatus.CLEAN, taskService.getTaskById(task.getTaskId()).orElseThrow().getCleaningStatus());

        taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.INSPECTED);
        assertEquals(CleaningStatus.INSPECTED, taskService.getTaskById(task.getTaskId()).orElseThrow().getCleaningStatus());
    }

    @Test
    @DisplayName("updateTaskStatus: invalid forward skip throws IllegalStateException")
    void testUpdateTaskStatus_InvalidForwardSkip() {
        HousekeepingTask task = taskService.createTask(101);
        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.CLEAN));
        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.INSPECTED));
    }

    @Test
    @DisplayName("updateTaskStatus: backward jump throws IllegalStateException")
    void testUpdateTaskStatus_BackwardJump() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.DIRTY));
    }

    @Test
    @DisplayName("updateTaskStatus: modifying an INSPECTED task throws IllegalStateException")
    void testUpdateTaskStatus_FromInspected_Terminal() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());
        taskService.markInspected(task.getTaskId());

        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.DIRTY));
        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.CLEANING));
        assertThrows(IllegalStateException.class, () -> taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.CLEAN));
    }

    // ================= 6. Room Status Independence =================

    @Test
    @DisplayName("Room Status Independence: createTask does not alter Room.roomStatus")
    void testRoomStatusIndependence_CreateTask() {
        RoomStatus initial = room101.getRoomStatus();
        taskService.createTask(101);
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: assignEmployee does not alter Room.roomStatus")
    void testRoomStatusIndependence_AssignEmployee() {
        HousekeepingTask task = taskService.createTask(101);
        RoomStatus initial = room101.getRoomStatus();
        taskService.assignEmployee(task.getTaskId(), 1, LocalDate.now());
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: startCleaning does not alter Room.roomStatus")
    void testRoomStatusIndependence_StartCleaning() {
        HousekeepingTask task = taskService.createTask(101);
        RoomStatus initial = room101.getRoomStatus();
        taskService.startCleaning(task.getTaskId());
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: markClean does not alter Room.roomStatus")
    void testRoomStatusIndependence_MarkClean() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        RoomStatus initial = room101.getRoomStatus();
        taskService.markClean(task.getTaskId(), LocalDate.now());
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: markInspected does not alter Room.roomStatus")
    void testRoomStatusIndependence_MarkInspected() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());
        RoomStatus initial = room101.getRoomStatus();
        taskService.markInspected(task.getTaskId());
        assertEquals(initial, room101.getRoomStatus());
    }

    // ================= 7. Query and Filtering Tests =================

    @Test
    @DisplayName("getTaskById: existing ID returns task, non-existent returns empty")
    void testGetTaskById() {
        HousekeepingTask task = taskService.createTask(101);
        assertTrue(taskService.getTaskById(task.getTaskId()).isPresent());
        assertTrue(taskService.getTaskById(9999).isEmpty());
    }

    @Test
    @DisplayName("getTasksByRoom: returns tasks for matching room only")
    void testGetTasksByRoom() {
        Room room102 = new Room("102", 2, BigDecimal.valueOf(160.00), RoomStatus.AVAILABLE);
        room102.setRoomId(102);
        fakeRoomDAO.save(room102);

        taskService.createTask(101);
        taskService.createTask(101);
        taskService.createTask(102);

        assertEquals(2, taskService.getTasksByRoom(101).size());
        assertEquals(1, taskService.getTasksByRoom(102).size());
    }

    @Test
    @DisplayName("getTasksByEmployee: returns tasks for assigned employee")
    void testGetTasksByEmployee() {
        HousekeepingTask task1 = taskService.createTask(101, 1, LocalDate.now());
        taskService.createTask(101); // unassigned

        List<HousekeepingTask> assigned = taskService.getTasksByEmployee(1);
        assertEquals(1, assigned.size());
        assertEquals(task1.getTaskId(), assigned.get(0).getTaskId());
    }

    @Test
    @DisplayName("getTasksByStatus: returns tasks matching requested cleaning status")
    void testGetTasksByStatus() {
        HousekeepingTask t1 = taskService.createTask(101);
        HousekeepingTask t2 = taskService.createTask(101);
        taskService.startCleaning(t2.getTaskId());

        assertEquals(1, taskService.getTasksByStatus(CleaningStatus.DIRTY).size());
        assertEquals(1, taskService.getTasksByStatus(CleaningStatus.CLEANING).size());
        assertEquals(0, taskService.getTasksByStatus(CleaningStatus.CLEAN).size());
    }

    // ================= 8. Absence of Deletion Methods =================

    @Test
    @DisplayName("Permanent Preservation: HousekeepingTaskService has zero delete methods")
    void testServiceHasNoDeleteMethods() {
        for (Method method : HousekeepingTaskService.class.getDeclaredMethods()) {
            assertFalse(method.getName().toLowerCase().contains("delete"),
                    "Service must not expose any delete method: " + method.getName());
            assertFalse(method.getName().toLowerCase().contains("remove"),
                    "Service must not expose any remove method: " + method.getName());
        }
    }

    // ================= 9. Constructor Null-Check Validations =================

    @Test
    @DisplayName("Constructor: throws NullPointerException on null dependencies")
    void testConstructorNullChecks() {
        assertThrows(NullPointerException.class, () -> new HousekeepingTaskService(null, fakeRoomDAO, fakeEmployeeDAO));
        assertThrows(NullPointerException.class, () -> new HousekeepingTaskService(fakeTaskDAO, null, fakeEmployeeDAO));
        assertThrows(NullPointerException.class, () -> new HousekeepingTaskService(fakeTaskDAO, fakeRoomDAO, null));
    }

    // ================= 10. Additional Edge Case Tests =================

    @Test
    @DisplayName("Invalid task ID on operations throws IllegalArgumentException")
    void testInvalidTaskId_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> taskService.getTaskById(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.getTasksByRoom(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.getTasksByEmployee(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.getTasksByStatus(null));
        assertThrows(IllegalArgumentException.class, () -> taskService.assignEmployee(0, 1, LocalDate.now()));
        assertThrows(IllegalArgumentException.class, () -> taskService.startCleaning(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.markClean(0, LocalDate.now()));
        assertThrows(IllegalArgumentException.class, () -> taskService.markInspected(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.restartCleaningCycle(0));
        assertThrows(IllegalArgumentException.class, () -> taskService.updateTaskStatus(0, CleaningStatus.CLEANING));
    }

    @Test
    @DisplayName("createTask: multiple rooms create isolated tasks")
    void testCreateTask_MultipleRooms_IsolatedTasks() {
        Room room202 = new Room("202", 2, BigDecimal.valueOf(180.00), RoomStatus.AVAILABLE);
        room202.setRoomId(202);
        fakeRoomDAO.save(room202);

        HousekeepingTask task1 = taskService.createTask(101);
        HousekeepingTask task2 = taskService.createTask(202);

        assertNotEquals(task1.getTaskId(), task2.getTaskId());
        assertEquals(101, task1.getRoom().getRoomId());
        assertEquals(202, task2.getRoom().getRoomId());
    }

    @Test
    @DisplayName("assignEmployee: past assignedDate is preserved")
    void testAssignEmployee_PastAssignedDate_Allowed() {
        HousekeepingTask task = taskService.createTask(101);
        LocalDate pastDate = LocalDate.now().minusDays(3);
        taskService.assignEmployee(task.getTaskId(), 1, pastDate);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(pastDate, updated.getAssignedDate());
    }

    @Test
    @DisplayName("assignEmployee: future assignedDate is preserved")
    void testAssignEmployee_FutureAssignedDate_Allowed() {
        HousekeepingTask task = taskService.createTask(101);
        LocalDate futureDate = LocalDate.now().plusDays(2);
        taskService.assignEmployee(task.getTaskId(), 1, futureDate);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(futureDate, updated.getAssignedDate());
    }

    @Test
    @DisplayName("startCleaning: calling when already CLEANING throws IllegalStateException")
    void testStartCleaning_AlreadyCleaning_ThrowsIllegalStateException() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        assertThrows(IllegalStateException.class, () -> taskService.startCleaning(task.getTaskId()));
    }

    @Test
    @DisplayName("markClean: null completedDate defaults to current date")
    void testMarkClean_NullCompletedDate_DefaultsToToday() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), null);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(LocalDate.now(), updated.getCompletedDate());
    }

    @Test
    @DisplayName("markClean: past completedDate is preserved accurately")
    void testMarkClean_PastCompletedDate_Preserved() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        LocalDate past = LocalDate.now().minusDays(1);
        taskService.markClean(task.getTaskId(), past);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(past, updated.getCompletedDate());
    }

    @Test
    @DisplayName("markClean: future completedDate is preserved accurately")
    void testMarkClean_FutureCompletedDate_Preserved() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        LocalDate future = LocalDate.now().plusDays(1);
        taskService.markClean(task.getTaskId(), future);

        HousekeepingTask updated = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(future, updated.getCompletedDate());
    }

    @Test
    @DisplayName("markInspected: calling when already INSPECTED throws IllegalStateException")
    void testMarkInspected_AlreadyInspected_ThrowsIllegalStateException() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), LocalDate.now());
        taskService.markInspected(task.getTaskId());

        assertThrows(IllegalStateException.class, () -> taskService.markInspected(task.getTaskId()));
    }

    @Test
    @DisplayName("updateTaskStatus: null status throws IllegalArgumentException")
    void testUpdateTaskStatus_NullStatus_ThrowsIllegalArgumentException() {
        HousekeepingTask task = taskService.createTask(101);
        assertThrows(IllegalArgumentException.class, () -> taskService.updateTaskStatus(task.getTaskId(), null));
    }

    @Test
    @DisplayName("updateTaskStatus: transition to same status is a safe no-op")
    void testUpdateTaskStatus_SameStatus_NoOp() {
        HousekeepingTask task = taskService.createTask(101);
        taskService.updateTaskStatus(task.getTaskId(), CleaningStatus.DIRTY);
        assertEquals(CleaningStatus.DIRTY, taskService.getTaskById(task.getTaskId()).orElseThrow().getCleaningStatus());
    }

    @Test
    @DisplayName("getTasksByRoom: returns empty list when no tasks exist for room")
    void testGetTasksByRoom_EmptyWhenNoTasks() {
        assertTrue(taskService.getTasksByRoom(999).isEmpty());
    }

    @Test
    @DisplayName("getTasksByEmployee: returns empty list when no tasks assigned to employee")
    void testGetTasksByEmployee_EmptyWhenNoTasks() {
        assertTrue(taskService.getTasksByEmployee(999).isEmpty());
    }

    @Test
    @DisplayName("getTasksByStatus: returns empty list when no tasks match status")
    void testGetTasksByStatus_EmptyWhenNoTasks() {
        assertTrue(taskService.getTasksByStatus(CleaningStatus.INSPECTED).isEmpty());
    }

    @Test
    @DisplayName("restartCleaningCycle: original task retains employee and completedDate")
    void testRestartCleaningCycle_OriginalTaskRetainsCompletedDateAndEmployee() {
        LocalDate assignDate = LocalDate.now().minusDays(2);
        LocalDate completeDate = LocalDate.now().minusDays(1);
        HousekeepingTask task = taskService.createTask(101, 1, assignDate);
        taskService.startCleaning(task.getTaskId());
        taskService.markClean(task.getTaskId(), completeDate);
        taskService.markInspected(task.getTaskId());

        HousekeepingTask newTask = taskService.restartCleaningCycle(task.getTaskId());
        assertNotNull(newTask);

        HousekeepingTask original = taskService.getTaskById(task.getTaskId()).orElseThrow();
        assertEquals(CleaningStatus.INSPECTED, original.getCleaningStatus());
        assertSame(housekeeper, original.getAssignedEmployee());
        assertEquals(assignDate, original.getAssignedDate());
        assertEquals(completeDate, original.getCompletedDate());
    }

    // ================= Test Double for Room =================

    private static class FakeGenericDAO<T> implements IGenericDAO<T> {
        private final Map<Integer, T> store = new HashMap<>();

        @Override
        public void save(T entity) {
            if (entity instanceof Room) {
                store.put(((Room) entity).getRoomId(), entity);
            }
        }

        @Override
        public T findById(int id) {
            return store.get(id);
        }

        @Override
        public List<T> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public T update(T entity) {
            save(entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            store.remove(id);
        }
    }

    private static class FakeEmployeeDAO implements com.hotel.Idao.IEmployeeDAO {
        private final Map<Integer, Employee> store = new HashMap<>();

        @Override
        public void save(Employee entity) {
            store.put(entity.getEmployeeId(), entity);
        }

        @Override
        public Employee findById(int id) {
            return store.get(id);
        }

        @Override
        public List<Employee> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Employee update(Employee entity) {
            store.put(entity.getEmployeeId(), entity);
            return entity;
        }

        @Override
        public void deleteById(int id) {
            store.remove(id);
        }

        @Override
        public Employee findByEmail(String email) { return null; }

        @Override
        public Employee findByUserId(int userId) { return null; }

        @Override
        public boolean existsByEmail(String email, int excludeEmployeeId) { return false; }

        @Override
        public boolean existsByPhone(String phone, int excludeEmployeeId) { return false; }
    }
}
