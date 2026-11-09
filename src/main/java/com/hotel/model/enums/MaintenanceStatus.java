package com.hotel.model.enums;

/**
 * Represents the current status of a maintenance request.
 */
public enum MaintenanceStatus {

    /** Request has been reported but not yet reviewed */
    REPORTED,

    /** Request has been reviewed and approved for work */
    APPROVED,

    /** Maintenance work is currently being performed */
    IN_PROGRESS,

    /** Maintenance work has been completed */
    COMPLETED,

    /** Request was cancelled (e.g., duplicate or no longer needed) */
    CANCELLED
}
