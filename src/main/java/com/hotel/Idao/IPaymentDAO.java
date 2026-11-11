package com.hotel.Idao;

import com.hotel.model.Invoice;
import com.hotel.model.Payment;
import com.hotel.model.enums.PaymentTransactionStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Specialized DAO interface for permanent Payment records.
 * Supports atomic single-transaction persistence with related Invoice settlement updates.
 */
public interface IPaymentDAO extends IGenericDAO<Payment> {

    List<Payment> findByBookingId(int bookingId);

    List<Payment> findByStatus(PaymentTransactionStatus status);

    List<Payment> findByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    Payment findByTransactionReference(String transactionReference);

    boolean existsByBookingId(int bookingId);

    /**
     * Atomically persists a new settled Payment and updates its Booking Invoice.
     */
    void savePaymentAndUpdateInvoice(Payment payment, Invoice invoice);

    /**
     * Atomically updates a confirmed Payment and updates its Booking Invoice.
     */
    Payment updatePaymentAndUpdateInvoice(Payment payment, Invoice invoice);
}
