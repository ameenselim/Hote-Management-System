package com.hotel.service;

import com.hotel.model.MaintenanceRequest;
import com.hotel.model.Room;
import com.hotel.model.enums.MaintenanceStatus;
import com.hotel.model.enums.Priority;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for MaintenanceRequest entity logic and validation.
 */
class MaintenanceRequestUnitTest {

    private Room room;

    @BeforeEach
    void setUp() {
        room = new Room("204", 2, new BigDecimal("120.00"), RoomStatus.AVAILABLE);
        room.setRoomId(204);
    }

    // ==================== Creation & Validation ====================

    @Test
    @DisplayName("Create valid MaintenanceRequest")
    void testCreateValidRequest() {
        LocalDateTime reportedDate = LocalDateTime.now();
        MaintenanceRequest request = new MaintenanceRequest(
                room,
                "AC Leak",
                "Water leaking from air conditioning unit",
                Priority.HIGH,
                reportedDate
        );

        assertEquals(room, request.getRoom());
        assertEquals("AC Leak", request.getIssueTitle());
        assertEquals("Water leaking from air conditioning unit", request.getIssueDescription());
        assertEquals(Priority.HIGH, request.getPriority());
        assertEquals(MaintenanceStatus.REPORTED, request.getStatus());
        assertEquals(reportedDate, request.getReportedDate());
        assertNull(request.getResolutionDate());
    }

    @Test
    @DisplayName("Null room throws IllegalArgumentException")
    void testNullRoomThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new MaintenanceRequest(null, "Title", "Desc", Priority.LOW, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Empty or null title throws IllegalArgumentException")
    void testInvalidTitleThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new MaintenanceRequest(room, null, "Desc", Priority.LOW, LocalDateTime.now())
        );
        assertThrows(IllegalArgumentException.class, () ->
                new MaintenanceRequest(room, "   ", "Desc", Priority.LOW, LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Empty or null description throws IllegalArgumentException")
    void testInvalidDescriptionThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new MaintenanceRequest(room, "Title", null, Priority.LOW, LocalDateTime.now())
        );
        assertThrows(IllegalArgumentException.class, () ->
                new MaintenanceRequest(room, "Title", "   ", Priority.LOW, LocalDateTime.now())
        );
    }

    // ==================== Priority Handling ====================

    @Test
    @DisplayName("Priority handling across all levels")
    void testPriorityLevels() {
        MaintenanceRequest request = new MaintenanceRequest(
                room, "Keycard Lock Issue", "Door lock battery low", Priority.LOW, LocalDateTime.now()
        );
        assertEquals(Priority.LOW, request.getPriority());

        request.setPriority(Priority.CRITICAL);
        assertEquals(Priority.CRITICAL, request.getPriority());

        request.setPriority(Priority.MEDIUM);
        assertEquals(Priority.MEDIUM, request.getPriority());
    }

    // ==================== Status Transitions ====================

    @Test
    @DisplayName("Valid status transitions from REPORTED to IN_PROGRESS to COMPLETED")
    void testValidStatusTransitions() {
        MaintenanceRequest request = new MaintenanceRequest(
                room, "Broken Tap", "Bathroom tap loose", Priority.MEDIUM, LocalDateTime.now()
        );
        assertEquals(MaintenanceStatus.REPORTED, request.getStatus());

        request.setStatus(MaintenanceStatus.APPROVED);
        assertEquals(MaintenanceStatus.APPROVED, request.getStatus());

        request.setStatus(MaintenanceStatus.IN_PROGRESS);
        assertEquals(MaintenanceStatus.IN_PROGRESS, request.getStatus());

        LocalDateTime resDate = LocalDateTime.now();
        request.complete("Replaced washer and tightened tap", resDate);

        assertEquals(MaintenanceStatus.COMPLETED, request.getStatus());
        assertEquals("Replaced washer and tightened tap", request.getResolutionNotes());
        assertEquals(resDate, request.getResolutionDate());
    }

    @Test
    @DisplayName("Completed maintenance cannot transition to another status")
    void testCompletedCannotChangeStatus() {
        MaintenanceRequest request = new MaintenanceRequest(
                room, "Broken Mirror", "Small crack", Priority.LOW, LocalDateTime.now()
        );
        request.complete("Mirror replaced", LocalDateTime.now());

        assertThrows(IllegalStateException.class, () ->
                request.setStatus(MaintenanceStatus.IN_PROGRESS)
        );
    }

    @Test
    @DisplayName("Cancelled maintenance cannot be completed")
    void testCancelledCannotBeCompleted() {
        MaintenanceRequest request = new MaintenanceRequest(
                room, "False Alarm", "Guest mistook sensor", Priority.LOW, LocalDateTime.now()
        );
        request.setStatus(MaintenanceStatus.CANCELLED);

        assertThrows(IllegalStateException.class, () ->
                request.complete("Trying to resolve", LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Staff assignment sets assignedStaffName")
    void testStaffAssignment() {
        MaintenanceRequest request = new MaintenanceRequest(
                room, "TV Broken", "No HDMI signal", Priority.LOW, LocalDateTime.now()
        );
        request.setAssignedStaffName("Mohamed Technician");
        assertEquals("Mohamed Technician", request.getAssignedStaffName());
    }
}
