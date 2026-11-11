package com.hotel.model.enums;

/**
 * Represents the current status of a housekeeping/cleaning task.
 */
public enum CleaningStatus {

    /** Task has been created but not yet assigned to staff */
    PENDING,

    /** Task has been assigned to a staff member */
    ASSIGNED,

    /** Cleaning is currently in progress */
    IN_PROGRESS,

    /** Cleaning is done, waiting for inspection */
    COMPLETED,

    /** Task has been inspected and approved */
    INSPECTED
}
