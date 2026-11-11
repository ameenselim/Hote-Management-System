package com.hotel.Idao;

import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.Refund;

import java.math.BigDecimal;
import java.util.List;

/**
 * Specialized DAO interface for permanent Refund records.
 * Supports atomic single-transaction updates across Refund, Payment, and Invoice.
 */
public interface IRefundDAO extends IGenericDAO<Refund> {

    List<Refund> findByPaymentId(int paymentId);

    BigDecimal getCumulativeCompletedRefundAmount(int paymentId);

    boolean existsByPaymentId(int paymentId);

    boolean existsByBookingId(int bookingId);

    /**
     * Atomically persists a completed Refund, updates its Payment status, and updates the Invoice if present.
     */
    void saveRefundUpdatePaymentAndInvoice(Refund refund, Payment payment, Invoice invoice);

    /**
     * Atomically updates an existing Refund, updates its Payment status, and updates the Invoice if present.
     */
    Refund updateRefundPaymentAndInvoice(Refund refund, Payment payment, Invoice invoice);
}
