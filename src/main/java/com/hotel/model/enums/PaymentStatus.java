package com.hotel.model.enums;

/**
 * Represents the current status of a payment or refund transaction.
 */
public enum PaymentStatus {

    /** Transaction has been initiated but not yet completed */
    PENDING,

    /** Transaction completed successfully */
    COMPLETED,

    /** Transaction failed due to an error or rejection */
    FAILED,

    /** Transaction was cancelled before completion */
    CANCELLED
}
