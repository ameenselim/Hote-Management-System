package com.hotel.model.enums;

/**
 * Represents the priority level for maintenance requests and tasks.
 */
public enum Priority {

    /** Non-urgent issue that can wait */
    LOW,

    /** Standard priority, should be handled within normal schedule */
    MEDIUM,

    /** Important issue that should be addressed soon */
    HIGH,

    /** Critical issue requiring immediate attention (e.g., water leak, power outage) */
    CRITICAL
}
