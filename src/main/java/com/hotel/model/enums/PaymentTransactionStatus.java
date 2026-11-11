package com.hotel.model.enums;

/**
 * Lifecycle status of an individual Payment transaction.
 */
public enum PaymentTransactionStatus {
    PENDING,
    PAID,
    FAILED,
    PARTIALLY_REFUNDED,
    REFUNDED
}
