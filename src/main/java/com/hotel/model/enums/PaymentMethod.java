package com.hotel.model.enums;

/**
 * Represents the method used to make a payment.
 */
public enum PaymentMethod {

    /** Payment made using physical cash */
    CASH,

    /** Payment made using a credit card (Visa, MasterCard, etc.) */
    CREDIT_CARD,

    /** Payment made using a debit card */
    DEBIT_CARD,

    /** Payment made via bank wire transfer */
    BANK_TRANSFER,

    /** Payment made through an online payment gateway (PayPal, Stripe, etc.) */
    ONLINE_PAYMENT
}
