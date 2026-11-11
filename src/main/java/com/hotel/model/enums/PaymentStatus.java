package com.hotel.model.enums;

/**
 * Settlement status of an Invoice only.
 * Individual payment transactions use PaymentTransactionStatus.
 * Refunds use RefundStatus.
 */
public enum PaymentStatus {
    PENDING,
    PARTIALLY_PAID,
    PAID,
    REFUNDED
}
