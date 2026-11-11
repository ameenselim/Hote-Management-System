package com.hotel.service;

import com.hotel.model.HousekeepingTask;
import com.hotel.model.Room;
import com.hotel.model.enums.CleaningStatus;
import com.hotel.model.enums.RoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for HousekeepingTask entity logic and validation.
 */
class HousekeepingTaskUnitTest {

    private Room room;

    @BeforeEach
    void setUp() {
        room = new Room("305", 2, new BigDecimal("180.00"), RoomStatus.AVAILABLE);
        room.setRoomId(305);
    }

    // ==================== Creation & Validation ====================

    @Test
    @DisplayName("Create valid HousekeepingTask with initial PENDING status")
    void testCreateValidTask() {
        LocalDate scheduledDate = LocalDate.now().plusDays(1);
        HousekeepingTask task = new HousekeepingTask(room, "Deep cleaning after checkout", scheduledDate);

        assertEquals(room, task.getRoom());
        assertEquals("Deep cleaning after checkout", task.getTaskDescription());
        assertEquals(scheduledDate, task.getScheduledDate());
        assertEquals(CleaningStatus.PENDING, task.getCleaningStatus());
        assertFalse(task.isInspected());
        assertNull(task.getCompletionDate());
    }

    @Test
    @DisplayName("Null room throws IllegalArgumentException")
    void testNullRoomThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new HousekeepingTask(null, "Cleaning", LocalDate.now())
        );
    }

    @Test
    @DisplayName("Empty or null description throws IllegalArgumentException")
    void testInvalidDescriptionThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new HousekeepingTask(room, null, LocalDate.now())
        );
        assertThrows(IllegalArgumentException.class, () ->
                new HousekeepingTask(room, "   ", LocalDate.now())
        );
    }

    @Test
    @DisplayName("Null scheduled date throws IllegalArgumentException")
    void testNullScheduledDateThrows() {
        assertThrows(IllegalArgumentException.class, () ->
                new HousekeepingTask(room, "Cleaning", null)
        );
    }

    // ==================== Assignment ====================

    @Test
    @DisplayName("Worker assignment updates staff name and status")
    void testWorkerAssignment() {
        HousekeepingTask task = new HousekeepingTask(room, "Standard Turnover", LocalDate.now());
        task.setAssignedStaffName("Fatima Housekeeper");
        task.setCleaningStatus(CleaningStatus.ASSIGNED);

        assertEquals("Fatima Housekeeper", task.getAssignedStaffName());
        assertEquals(CleaningStatus.ASSIGNED, task.getCleaningStatus());
    }

    // ==================== Cleaning Status Updates ====================

    @Test
    @DisplayName("Cleaning status transitions through lifecycle")
    void testStatusTransitions() {
        HousekeepingTask task = new HousekeepingTask(room, "Linen Change", LocalDate.now());
        assertEquals(CleaningStatus.PENDING, task.getCleaningStatus());

        task.setCleaningStatus(CleaningStatus.IN_PROGRESS);
        assertEquals(CleaningStatus.IN_PROGRESS, task.getCleaningStatus());

        LocalDateTime completedAt = LocalDateTime.now();
        task.completeTask(completedAt);
        assertEquals(CleaningStatus.COMPLETED, task.getCleaningStatus());
        assertEquals(completedAt, task.getCompletionDate());

        task.inspect("Room is spotless and sanitized");
        assertEquals(CleaningStatus.INSPECTED, task.getCleaningStatus());
        assertTrue(task.isInspected());
        assertEquals("Room is spotless and sanitized", task.getInspectionNotes());
    }

    // ==================== Completion & Inspection Constraints ====================

    @Test
    @DisplayName("Completing an already completed task throws IllegalStateException")
    void testCompleteAlreadyCompletedThrows() {
        HousekeepingTask task = new HousekeepingTask(room, "Sanitize", LocalDate.now());
        task.completeTask(LocalDateTime.now());

        assertThrows(IllegalStateException.class, () ->
                task.completeTask(LocalDateTime.now())
        );
    }

    @Test
    @DisplayName("Inspecting a task that is not COMPLETED throws IllegalStateException")
    void testInspectNonCompletedThrows() {
        HousekeepingTask task = new HousekeepingTask(room, "Sanitize", LocalDate.now());
        assertEquals(CleaningStatus.PENDING, task.getCleaningStatus());

        assertThrows(IllegalStateException.class, () ->
                task.inspect("Looks fine")
        );
    }

    @Test
    @DisplayName("Inspected task cannot transition back to another status")
    void testInspectedCannotRevertStatus() {
        HousekeepingTask task = new HousekeepingTask(room, "Daily refresh", LocalDate.now());
        task.completeTask(LocalDateTime.now());
        task.inspect("Approved");

        assertThrows(IllegalStateException.class, () ->
                task.setCleaningStatus(CleaningStatus.IN_PROGRESS)
        );
    }
}
