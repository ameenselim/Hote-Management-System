package com.hotel.service;

import com.hotel.Idao.IGenericDAO;
import com.hotel.model.Employee;
import com.hotel.model.MaintenanceRequest;
import com.hotel.model.Role;
import com.hotel.model.Room;
import com.hotel.model.User;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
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

class MaintenanceRequestServiceUnitTest {

    private FakeMaintenanceRequestDAO fakeRequestDAO;
    private FakeGenericDAO<Room> fakeRoomDAO;
    private FakeEmployeeDAO fakeEmployeeDAO;
    private MaintenanceRequestService requestService;

    private Room room101;
    private Employee technician;
    private Employee housekeeper;
    private Employee inactiveTechnician;

    @BeforeEach
    void setUp() {
        fakeRequestDAO = new FakeMaintenanceRequestDAO();
        fakeRoomDAO = new FakeGenericDAO<>();
        fakeEmployeeDAO = new FakeEmployeeDAO();

        requestService = new MaintenanceRequestService(fakeRequestDAO, fakeRoomDAO, fakeEmployeeDAO);

        // Setup test room
        room101 = new Room("101", 2, BigDecimal.valueOf(150.00), RoomStatus.AVAILABLE);
        room101.setRoomId(101);
        fakeRoomDAO.save(room101);

        // Setup technician with active user & MAINTENANCE role
        Role maintenanceRole = new Role(1, RoleType.MAINTENANCE);
        User user1 = new User("tech1", "hashed_pwd", maintenanceRole, true);
        user1.setUserId(11);
        technician = new Employee("Bob Tech", "0101111111", "bob@hotel.com", "Technician", LocalDate.now(), BigDecimal.valueOf(1200.00), user1);
        technician.setEmployeeId(1);
        fakeEmployeeDAO.save(technician);

        // Setup housekeeper with active user & HOUSEKEEPING role
        Role housekeepingRole = new Role(2, RoleType.HOUSEKEEPING);
        User user2 = new User("cleaner1", "hashed_pwd", housekeepingRole, true);
        user2.setUserId(12);
        housekeeper = new Employee("Alice Cleaner", "0102222222", "alice@hotel.com", "Housekeeper", LocalDate.now(), BigDecimal.valueOf(1000.00), user2);
        housekeeper.setEmployeeId(2);
        fakeEmployeeDAO.save(housekeeper);

        // Setup inactive technician
        User user3 = new User("tech2", "hashed_pwd", maintenanceRole, false);
        user3.setUserId(13);
        inactiveTechnician = new Employee("Charlie Idle", "0103333333", "charlie@hotel.com", "Technician", LocalDate.now(), BigDecimal.valueOf(1200.00), user3);
        inactiveTechnician.setEmployeeId(3);
        fakeEmployeeDAO.save(inactiveTechnician);
    }

    // ================= 1. Creation Tests =================

    @Test
    @DisplayName("createRequest: valid room and description creates PENDING request with default MEDIUM priority")
    void testCreateRequest_DefaultPriority() {
        MaintenanceRequest req = requestService.createRequest(101, "Fix leaking tap in bathroom", null);
        assertNotNull(req);
        assertTrue(req.getRequestId() > 0);
        assertEquals(MaintenanceStatus.PENDING, req.getStatus());
        assertEquals(Priority.MEDIUM, req.getPriority());
        assertEquals("Fix leaking tap in bathroom", req.getDescription());
        assertNull(req.getClarificationNotes());
        assertEquals(LocalDate.now(), req.getCreatedDate());
        assertNull(req.getResolvedDate());
        assertSame(room101, req.getRoom());
        assertNull(req.getAssignedEmployee());
    }

    @Test
    @DisplayName("createRequest: with explicit priority creates request with that priority")
    void testCreateRequest_CustomPriority() {
        MaintenanceRequest req = requestService.createRequest(101, "Power outage in room", Priority.URGENT);
        assertEquals(Priority.URGENT, req.getPriority());
    }

    @Test
    @DisplayName("createRequest: rejects non-existent room")
    void testCreateRequest_NonExistentRoom() {
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(999, "Issue", Priority.LOW));
    }

    @Test
    @DisplayName("createRequest: rejects invalid room ID")
    void testCreateRequest_InvalidRoomId() {
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(0, "Issue", Priority.LOW));
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(-1, "Issue", Priority.LOW));
    }

    @Test
    @DisplayName("createRequest: rejects null or blank description")
    void testCreateRequest_NullOrBlankDescription() {
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, null, Priority.LOW));
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, "", Priority.LOW));
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, "   ", Priority.LOW));
    }

    @Test
    @DisplayName("createRequest: rejects description longer than 500 characters")
    void testCreateRequest_DescriptionTooLong() {
        String longDesc = "A".repeat(501);
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, longDesc, Priority.LOW));
    }

    @Test
    @DisplayName("createRequest: with eligible technician succeeds")
    void testCreateRequest_WithEligibleTechnician() {
        MaintenanceRequest req = requestService.createRequest(101, 1, "AC fan noisy", Priority.HIGH);
        assertNotNull(req);
        assertSame(technician, req.getAssignedEmployee());
    }

    @Test
    @DisplayName("createRequest: with non-existent employee throws IllegalArgumentException")
    void testCreateRequest_NonExistentEmployee() {
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, 999, "AC noisy", Priority.HIGH));
    }

    @Test
    @DisplayName("createRequest: with inactive user throws IllegalStateException")
    void testCreateRequest_InactiveUser() {
        assertThrows(IllegalStateException.class, () -> requestService.createRequest(101, 3, "AC noisy", Priority.HIGH));
    }

    @Test
    @DisplayName("createRequest: with non-maintenance role throws IllegalArgumentException")
    void testCreateRequest_WrongRole() {
        assertThrows(IllegalArgumentException.class, () -> requestService.createRequest(101, 2, "AC noisy", Priority.HIGH));
    }

    // ================= 2. Assignment & Reassignment Tests =================

    @Test
    @DisplayName("assignEmployee: when PENDING assigns technician")
    void testAssignEmployee_WhenPending() {
        MaintenanceRequest req = requestService.createRequest(101, "Light bulb blown", Priority.LOW);
        requestService.assignEmployee(req.getRequestId(), 1);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertSame(technician, updated.getAssignedEmployee());
    }

    @Test
    @DisplayName("assignEmployee: when IN_PROGRESS reassigns technician")
    void testAssignEmployee_WhenInProgress() {
        MaintenanceRequest req = requestService.createRequest(101, 1, "Plumbing leak", Priority.HIGH);
        requestService.startProgress(req.getRequestId());

        User user4 = new User("tech4", "pwd", new Role(4, RoleType.MAINTENANCE), true);
        Employee tech2 = new Employee("Dan Tech", "0104444444", "dan@hotel.com", "Technician", LocalDate.now(), BigDecimal.valueOf(1200.00), user4);
        tech2.setEmployeeId(4);
        fakeEmployeeDAO.save(tech2);

        requestService.assignEmployee(req.getRequestId(), 4);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertSame(tech2, updated.getAssignedEmployee());
    }

    @Test
    @DisplayName("assignEmployee: rejects assignment when request is already RESOLVED")
    void testAssignEmployee_RejectsWhenResolved() {
        MaintenanceRequest req = requestService.createRequest(101, 1, "Door hinge loose", Priority.LOW);
        requestService.markResolved(req.getRequestId(), LocalDate.now());

        assertThrows(IllegalStateException.class, () -> requestService.assignEmployee(req.getRequestId(), 1));
    }

    // ================= 3. Status Transition Operations =================

    @Test
    @DisplayName("startProgress: from PENDING transitions to IN_PROGRESS")
    void testStartProgress_FromPending() {
        MaintenanceRequest req = requestService.createRequest(101, "Window lock broken", Priority.MEDIUM);
        requestService.startProgress(req.getRequestId());

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(MaintenanceStatus.IN_PROGRESS, updated.getStatus());
    }

    @Test
    @DisplayName("startProgress: rejects starting from IN_PROGRESS or RESOLVED")
    void testStartProgress_InvalidStatus_ThrowsException() {
        MaintenanceRequest req = requestService.createRequest(101, "Window lock broken", Priority.MEDIUM);
        requestService.startProgress(req.getRequestId());
        assertThrows(IllegalStateException.class, () -> requestService.startProgress(req.getRequestId()));

        requestService.markResolved(req.getRequestId(), LocalDate.now());
        assertThrows(IllegalStateException.class, () -> requestService.startProgress(req.getRequestId()));
    }

    @Test
    @DisplayName("markResolved: from IN_PROGRESS transitions to RESOLVED and sets resolvedDate")
    void testMarkResolved_FromInProgress() {
        MaintenanceRequest req = requestService.createRequest(101, "TV remote not working", Priority.LOW);
        requestService.startProgress(req.getRequestId());

        LocalDate resDate = LocalDate.now();
        requestService.markResolved(req.getRequestId(), resDate);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(MaintenanceStatus.RESOLVED, updated.getStatus());
        assertEquals(resDate, updated.getResolvedDate());
    }

    @Test
    @DisplayName("markResolved: direct resolution from PENDING allowed for trivial issues")
    void testMarkResolved_DirectFromPending() {
        MaintenanceRequest req = requestService.createRequest(101, "Reset digital safe code", Priority.LOW);
        requestService.markResolved(req.getRequestId(), null);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(MaintenanceStatus.RESOLVED, updated.getStatus());
        assertEquals(LocalDate.now(), updated.getResolvedDate());
    }

    @Test
    @DisplayName("markResolved: rejects resolving an already RESOLVED request")
    void testMarkResolved_AlreadyResolved() {
        MaintenanceRequest req = requestService.createRequest(101, "Fix curtain rail", Priority.LOW);
        requestService.markResolved(req.getRequestId(), LocalDate.now());

        assertThrows(IllegalStateException.class, () -> requestService.markResolved(req.getRequestId(), LocalDate.now()));
    }

    @Test
    @DisplayName("updateRequestStatus: valid progressions succeed")
    void testUpdateRequestStatus_ValidProgressions() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue A", Priority.LOW);
        requestService.updateRequestStatus(req.getRequestId(), MaintenanceStatus.IN_PROGRESS);
        assertEquals(MaintenanceStatus.IN_PROGRESS, requestService.getRequestById(req.getRequestId()).orElseThrow().getStatus());

        requestService.updateRequestStatus(req.getRequestId(), MaintenanceStatus.RESOLVED);
        assertEquals(MaintenanceStatus.RESOLVED, requestService.getRequestById(req.getRequestId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("updateRequestStatus: reopening a RESOLVED request throws IllegalStateException")
    void testUpdateRequestStatus_ReopeningResolvedThrowsException() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue B", Priority.LOW);
        requestService.markResolved(req.getRequestId(), LocalDate.now());

        assertThrows(IllegalStateException.class, () -> requestService.updateRequestStatus(req.getRequestId(), MaintenanceStatus.PENDING));
        assertThrows(IllegalStateException.class, () -> requestService.updateRequestStatus(req.getRequestId(), MaintenanceStatus.IN_PROGRESS));
    }

    // ================= 4. Option B: Historical Clarifications =================

    @Test
    @DisplayName("addClarification: appends to clarificationNotes without modifying original description")
    void testAddClarification_PreservesOriginalDescription() {
        String originalDescription = "AC making knocking sound";
        MaintenanceRequest req = requestService.createRequest(101, originalDescription, Priority.HIGH);

        requestService.addClarification(req.getRequestId(), "Technician checked: compressor fan loose.");

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        // Original description must remain 100% identical!
        assertEquals(originalDescription, updated.getDescription());

        // Clarification notes must contain timestamped entry
        assertNotNull(updated.getClarificationNotes());
        assertTrue(updated.getClarificationNotes().contains("Technician checked: compressor fan loose."));
        assertTrue(updated.getClarificationNotes().contains(LocalDate.now().toString()));
    }

    @Test
    @DisplayName("addClarification: multiple clarifications concatenate with newline")
    void testAddClarification_MultipleEntries() {
        MaintenanceRequest req = requestService.createRequest(101, "Water heater leaking", Priority.URGENT);

        requestService.addClarification(req.getRequestId(), "First inspection: valve replacement required.");
        requestService.addClarification(req.getRequestId(), "Part ordered: ETA 2 days.");

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals("Water heater leaking", updated.getDescription());
        assertTrue(updated.getClarificationNotes().contains("valve replacement required"));
        assertTrue(updated.getClarificationNotes().contains("ETA 2 days"));
        assertTrue(updated.getClarificationNotes().contains("\n"));
    }

    @Test
    @DisplayName("addClarification: rejects blank or null clarification note")
    void testAddClarification_BlankOrNullNote() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);

        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(req.getRequestId(), null));
        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(req.getRequestId(), ""));
        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(req.getRequestId(), "   "));
    }

    @Test
    @DisplayName("addClarification: rejects clarification if total exceeds 1000 characters")
    void testAddClarification_Exceeds1000Chars() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        String massiveNote = "X".repeat(990);

        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(req.getRequestId(), massiveNote));
    }

    // ================= 5. Room Status Independence =================

    @Test
    @DisplayName("Room Status Independence: createRequest does not alter Room.roomStatus")
    void testRoomStatusIndependence_CreateRequest() {
        RoomStatus initial = room101.getRoomStatus();
        requestService.createRequest(101, "Desc", Priority.LOW);
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: assignEmployee does not alter Room.roomStatus")
    void testRoomStatusIndependence_AssignEmployee() {
        MaintenanceRequest req = requestService.createRequest(101, "Desc", Priority.LOW);
        RoomStatus initial = room101.getRoomStatus();
        requestService.assignEmployee(req.getRequestId(), 1);
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: startProgress does not alter Room.roomStatus")
    void testRoomStatusIndependence_StartProgress() {
        MaintenanceRequest req = requestService.createRequest(101, "Desc", Priority.LOW);
        RoomStatus initial = room101.getRoomStatus();
        requestService.startProgress(req.getRequestId());
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: markResolved does not alter Room.roomStatus")
    void testRoomStatusIndependence_MarkResolved() {
        MaintenanceRequest req = requestService.createRequest(101, "Desc", Priority.LOW);
        requestService.startProgress(req.getRequestId());
        RoomStatus initial = room101.getRoomStatus();
        requestService.markResolved(req.getRequestId(), LocalDate.now());
        assertEquals(initial, room101.getRoomStatus());
    }

    @Test
    @DisplayName("Room Status Independence: addClarification does not alter Room.roomStatus")
    void testRoomStatusIndependence_AddClarification() {
        MaintenanceRequest req = requestService.createRequest(101, "Desc", Priority.LOW);
        RoomStatus initial = room101.getRoomStatus();
        requestService.addClarification(req.getRequestId(), "Clarification note");
        assertEquals(initial, room101.getRoomStatus());
    }

    // ================= 6. Query and Filtering Tests =================

    @Test
    @DisplayName("getRequestById: existing ID returns request, non-existent returns empty")
    void testGetRequestById() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        assertTrue(requestService.getRequestById(req.getRequestId()).isPresent());
        assertTrue(requestService.getRequestById(9999).isEmpty());
    }

    @Test
    @DisplayName("getRequestsByRoom: returns requests for room")
    void testGetRequestsByRoom() {
        Room room102 = new Room("102", 2, BigDecimal.valueOf(160.00), RoomStatus.AVAILABLE);
        room102.setRoomId(102);
        fakeRoomDAO.save(room102);

        requestService.createRequest(101, "Issue 1", Priority.LOW);
        requestService.createRequest(101, "Issue 2", Priority.HIGH);
        requestService.createRequest(102, "Issue 3", Priority.MEDIUM);

        assertEquals(2, requestService.getRequestsByRoom(101).size());
        assertEquals(1, requestService.getRequestsByRoom(102).size());
    }

    @Test
    @DisplayName("getRequestsByEmployee: returns requests for employee")
    void testGetRequestsByEmployee() {
        MaintenanceRequest req1 = requestService.createRequest(101, 1, "Issue 1", Priority.LOW);
        requestService.createRequest(101, "Issue 2", Priority.LOW); // unassigned

        List<MaintenanceRequest> assigned = requestService.getRequestsByEmployee(1);
        assertEquals(1, assigned.size());
        assertEquals(req1.getRequestId(), assigned.get(0).getRequestId());
    }

    @Test
    @DisplayName("getRequestsByStatus: returns matching status")
    void testGetRequestsByStatus() {
        MaintenanceRequest r1 = requestService.createRequest(101, "Issue 1", Priority.LOW);
        MaintenanceRequest r2 = requestService.createRequest(101, "Issue 2", Priority.LOW);
        requestService.startProgress(r2.getRequestId());

        assertEquals(1, requestService.getRequestsByStatus(MaintenanceStatus.PENDING).size());
        assertEquals(1, requestService.getRequestsByStatus(MaintenanceStatus.IN_PROGRESS).size());
        assertEquals(0, requestService.getRequestsByStatus(MaintenanceStatus.RESOLVED).size());
    }

    @Test
    @DisplayName("getRequestsByPriority: returns matching priority")
    void testGetRequestsByPriority() {
        requestService.createRequest(101, "Issue 1", Priority.LOW);
        requestService.createRequest(101, "Issue 2", Priority.HIGH);
        requestService.createRequest(101, "Issue 3", Priority.HIGH);

        assertEquals(1, requestService.getRequestsByPriority(Priority.LOW).size());
        assertEquals(2, requestService.getRequestsByPriority(Priority.HIGH).size());
        assertEquals(0, requestService.getRequestsByPriority(Priority.URGENT).size());
    }

    // ================= 7. Absence of Deletion Methods =================

    @Test
    @DisplayName("Permanent Preservation: MaintenanceRequestService has zero delete methods")
    void testServiceHasNoDeleteMethods() {
        for (Method method : MaintenanceRequestService.class.getDeclaredMethods()) {
            assertFalse(method.getName().toLowerCase().contains("delete"),
                    "Service must not expose any delete method: " + method.getName());
            assertFalse(method.getName().toLowerCase().contains("remove"),
                    "Service must not expose any remove method: " + method.getName());
        }
    }

    // ================= 8. Constructor Null-Check Validations =================

    @Test
    @DisplayName("Constructor: throws NullPointerException on null dependencies")
    void testConstructorNullChecks() {
        assertThrows(NullPointerException.class, () -> new MaintenanceRequestService(null, fakeRoomDAO, fakeEmployeeDAO));
        assertThrows(NullPointerException.class, () -> new MaintenanceRequestService(fakeRequestDAO, null, fakeEmployeeDAO));
        assertThrows(NullPointerException.class, () -> new MaintenanceRequestService(fakeRequestDAO, fakeRoomDAO, null));
    }

    // ================= 9. Additional Edge Case Tests =================

    @Test
    @DisplayName("Invalid request ID throws IllegalArgumentException")
    void testInvalidRequestId_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> requestService.getRequestById(0));
        assertThrows(IllegalArgumentException.class, () -> requestService.getRequestsByRoom(0));
        assertThrows(IllegalArgumentException.class, () -> requestService.getRequestsByEmployee(0));
        assertThrows(IllegalArgumentException.class, () -> requestService.getRequestsByStatus(null));
        assertThrows(IllegalArgumentException.class, () -> requestService.getRequestsByPriority(null));
        assertThrows(IllegalArgumentException.class, () -> requestService.assignEmployee(0, 1));
        assertThrows(IllegalArgumentException.class, () -> requestService.startProgress(0));
        assertThrows(IllegalArgumentException.class, () -> requestService.markResolved(0, LocalDate.now()));
        assertThrows(IllegalArgumentException.class, () -> requestService.updateRequestStatus(0, MaintenanceStatus.IN_PROGRESS));
        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(0, "Note"));
    }

    @Test
    @DisplayName("createRequest: description is trimmed before saving")
    void testCreateRequest_TrimDescription_SavedCleanly() {
        MaintenanceRequest req = requestService.createRequest(101, "   Loose door handle   ", Priority.LOW);
        assertEquals("Loose door handle", req.getDescription());
    }

    @Test
    @DisplayName("createRequest: multiple rooms create isolated requests")
    void testCreateRequest_MultipleRooms_IsolatedRequests() {
        Room room202 = new Room("202", 2, BigDecimal.valueOf(180.00), RoomStatus.AVAILABLE);
        room202.setRoomId(202);
        fakeRoomDAO.save(room202);

        MaintenanceRequest r1 = requestService.createRequest(101, "Issue in 101", Priority.LOW);
        MaintenanceRequest r2 = requestService.createRequest(202, "Issue in 202", Priority.HIGH);

        assertNotEquals(r1.getRequestId(), r2.getRequestId());
        assertEquals(101, r1.getRoom().getRoomId());
        assertEquals(202, r2.getRoom().getRoomId());
    }

    @Test
    @DisplayName("assignEmployee: non-existent request throws IllegalArgumentException")
    void testAssignEmployee_NonExistentRequest_ThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> requestService.assignEmployee(999, 1));
    }

    @Test
    @DisplayName("assignEmployee: assigning same technician succeeds")
    void testAssignEmployee_SameTechnician_Succeeds() {
        MaintenanceRequest req = requestService.createRequest(101, 1, "Issue", Priority.LOW);
        requestService.assignEmployee(req.getRequestId(), 1);
        assertSame(technician, requestService.getRequestById(req.getRequestId()).orElseThrow().getAssignedEmployee());
    }

    @Test
    @DisplayName("startProgress: non-existent request throws IllegalArgumentException")
    void testStartProgress_NonExistentRequest_ThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> requestService.startProgress(999));
    }

    @Test
    @DisplayName("markResolved: past resolvedDate is preserved accurately")
    void testMarkResolved_PastResolvedDate_Preserved() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        LocalDate past = LocalDate.now().minusDays(2);
        requestService.markResolved(req.getRequestId(), past);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(past, updated.getResolvedDate());
    }

    @Test
    @DisplayName("markResolved: future resolvedDate is preserved accurately")
    void testMarkResolved_FutureResolvedDate_Preserved() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        LocalDate future = LocalDate.now().plusDays(2);
        requestService.markResolved(req.getRequestId(), future);

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(future, updated.getResolvedDate());
    }

    @Test
    @DisplayName("updateRequestStatus: null status throws IllegalArgumentException")
    void testUpdateRequestStatus_NullStatus_ThrowsIllegalArgumentException() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        assertThrows(IllegalArgumentException.class, () -> requestService.updateRequestStatus(req.getRequestId(), null));
    }

    @Test
    @DisplayName("updateRequestStatus: transition to same status is a safe no-op")
    void testUpdateRequestStatus_SameStatus_NoOp() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        requestService.updateRequestStatus(req.getRequestId(), MaintenanceStatus.PENDING);
        assertEquals(MaintenanceStatus.PENDING, requestService.getRequestById(req.getRequestId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("addClarification: non-existent request throws IllegalArgumentException")
    void testAddClarification_NonExistentRequest_ThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> requestService.addClarification(999, "Note"));
    }

    @Test
    @DisplayName("getRequestsByRoom: returns empty list when no requests exist for room")
    void testGetRequestsByRoom_EmptyWhenNoRequests() {
        assertTrue(requestService.getRequestsByRoom(999).isEmpty());
    }

    @Test
    @DisplayName("getRequestsByEmployee: returns empty list when no requests assigned to employee")
    void testGetRequestsByEmployee_EmptyWhenNoRequests() {
        assertTrue(requestService.getRequestsByEmployee(999).isEmpty());
    }

    @Test
    @DisplayName("createdDate: remains constant across status updates and clarifications")
    void testImmutableCreatedDate_RemainsConstantAcrossUpdates() {
        MaintenanceRequest req = requestService.createRequest(101, "Issue", Priority.LOW);
        LocalDate originalDate = req.getCreatedDate();

        requestService.startProgress(req.getRequestId());
        requestService.addClarification(req.getRequestId(), "Part ordered");
        requestService.markResolved(req.getRequestId(), LocalDate.now());

        MaintenanceRequest updated = requestService.getRequestById(req.getRequestId()).orElseThrow();
        assertEquals(originalDate, updated.getCreatedDate());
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
